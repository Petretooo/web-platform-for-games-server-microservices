package com.platform.security.service;

import com.platform.security.client.UserServiceClient;
import com.platform.security.config.SessionSecurityContextRepository;
import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.JwtResponse;
import com.platform.security.model.Role;
import com.platform.security.model.User;
import com.platform.security.service.jwt.JwtProvider;
import com.platform.security.util.RoleEnum;
import com.platform.security.util.UserServiceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * The authentication and registration operations over the user service: sign-in authenticates
 * against the local user details service and issues the platform JWT, sign-up creates the user
 * through the user service, and the current identity is read from the security context.
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

  /**
   * The manager authenticating the login form against the user details service.
   */
  private final AuthenticationManager authenticationManager;

  /**
   * The load-balanced template calling the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The encoder hashing the chosen password before the user is created.
   */
  private final PasswordEncoder encoder;

  /**
   * The provider issuing the platform JWT.
   */
  private final JwtProvider jwtProvider;

  /**
   * The repository persisting the security context into the session.
   */
  private final SessionSecurityContextRepository securityContextRepository;

  /**
   * {@inheritDoc}
   */
  @Override
  public JwtResponse authenticateUser(
      LoginForm loginRequest, HttpServletRequest request, HttpServletResponse response) {

    Authentication authentication =
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                loginRequest.username(), loginRequest.password()));

    SecurityContext context = SecurityContextHolder.getContext();
    context.setAuthentication(authentication);

    securityContextRepository.saveContext(context, request, response);

    String jwt = jwtProvider.generateJwtToken(authentication);
    UserDetails userDetails = (UserDetails) authentication.getPrincipal();

    User user = fetchInternalUser(userDetails.getUsername());

    JwtResponse jwtResponse =
        new JwtResponse(
            jwt, user.getUserId(), userDetails.getUsername(), userDetails.getAuthorities());
    return jwtResponse;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public SignUpOutcome registerUser(SignUpForm signUpRequest) {

    User existingUser = lookupUser(signUpRequest.username());

    boolean usernameFree = existingUser == null;
    if (!usernameFree) {
      return SignUpOutcome.USERNAME_TAKEN;
    }

    User newUser =
        new User(
            signUpRequest.username(),
            signUpRequest.email(),
            encoder.encode(signUpRequest.password()));

    Set<Role> roles = new HashSet<>();
    Role defaultRole = new Role(RoleEnum.ROLE_USER);
    roles.add(defaultRole);
    newUser.setRoles(roles);

    createUser(newUser);

    return SignUpOutcome.SUCCESS;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public String getCurrentUsername() {

    Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

    String username;
    try {
      UserDetails userDetails = (UserDetails) principal;
      username = userDetails.getUsername();
    } catch (ClassCastException exception) {
      username = null;
    }
    return username;
  }

  private User fetchInternalUser(String username) {

    User user;
    try {
      user = userServiceClient.findInternalByUsername(username);
    } catch (org.springframework.web.client.HttpStatusCodeException exception) {
      // The user was just authenticated, so a 404 here is an upstream
      // inconsistency, not a missing user.
      throw new UserServiceException(exception.getMessage());
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
    return user;
  }

  private User lookupUser(String username) {

    User existingUser;
    try {
      existingUser = userServiceClient.findByUsername(username);
    } catch (org.springframework.web.client.HttpStatusCodeException exception) {
      // API-03: a 404 means the username is free, not an upstream outage.
      if (UserServiceClient.isNotFound(exception)) {
        return null;
      }
      throw new UserServiceException(exception.getMessage());
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
    return existingUser;
  }

  private void createUser(User newUser) {

    try {
      userServiceClient.createUser(newUser);
    } catch (org.springframework.web.client.HttpStatusCodeException exception) {
      // A duplicate email racing the username lookup is a conflict, not an outage.
      if (exception.getStatusCode() == org.springframework.http.HttpStatus.CONFLICT) {
        throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT, "Email is already taken!");
      }
      throw new UserServiceException(exception.getMessage());
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
  }
}
