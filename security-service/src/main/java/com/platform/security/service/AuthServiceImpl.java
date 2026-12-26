package com.platform.security.service;

import com.platform.security.client.UserServiceClient;
import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.CurrentUserResponse;
import com.platform.security.dto.response.JwtResponse;
import com.platform.security.model.Role;
import com.platform.security.model.User;
import com.platform.security.service.jwt.JwtProvider;
import com.platform.security.service.userdetails.UserPrincipal;
import com.platform.security.util.RoleEnum;
import com.platform.security.util.UserServiceException;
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
 * through the user service, and the current identity is read from the security context. Stateless
 * (SEC-08): sign-in never writes a session - the JWT is the only credential.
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
   * {@inheritDoc}
   */
  @Override
  public JwtResponse authenticateUser(LoginForm loginRequest) {

    Authentication authentication =
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                loginRequest.username(), loginRequest.password()));

    SecurityContext context = SecurityContextHolder.getContext();
    context.setAuthentication(authentication);

    String jwt = jwtProvider.generateJwtToken(authentication);
    if (!(authentication.getPrincipal() instanceof UserDetails userDetails)) {
      throw new UserServiceException("Authentication principal is not a UserDetails");
    }

    User user = fetchInternalUser(userDetails.getUsername());
    if (user == null) {
      throw new UserServiceException("Authenticated user not found: " + userDetails.getUsername());
    }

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

    // SEC-11: deliberate normalization - usernames are trimmed and stay
    // case-sensitive; emails are trimmed and lower-cased so the same
    // mailbox cannot be registered twice under different casing.
    String username = signUpRequest.username().trim();
    String email = signUpRequest.email().trim().toLowerCase(java.util.Locale.ROOT);

    User existingUser = lookupUser(username);

    boolean usernameFree = existingUser == null;
    if (!usernameFree) {
      return SignUpOutcome.USERNAME_TAKEN;
    }

    User newUser = new User(username, email, encoder.encode(signUpRequest.password()));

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
  public CurrentUserResponse getCurrentUser() {

    org.springframework.security.core.Authentication authentication =
        SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null) {
      return null;
    }
    Object principal = authentication.getPrincipal();

    if (principal instanceof UserPrincipal userPrincipal) {
      return new CurrentUserResponse(
          userPrincipal.getId(),
          userPrincipal.getUsername(),
          userPrincipal.getAuthorities().stream()
              .map(org.springframework.security.core.GrantedAuthority::getAuthority)
              .toList());
    }
    return null;
  }

  private User fetchInternalUser(String username) {

    User user;
    try {
      user = userServiceClient.findInternalByUsername(username);
    } catch (org.springframework.web.client.HttpStatusCodeException exception) {
      // The user was just authenticated, so a 404 here is an upstream
      // inconsistency, not a missing user.
      throw new UserServiceException(exception.getMessage(), exception);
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
      throw new UserServiceException(exception.getMessage(), exception);
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
    return existingUser;
  }

  private void createUser(User newUser) {

    try {
      userServiceClient.createUser(newUser);
    } catch (org.springframework.web.client.HttpStatusCodeException exception) {
      // A duplicate username/email racing the lookup is a conflict, not an
      // outage. The message does not say which field collided (SEC-11:
      // no enumeration of registered identifiers).
      if (exception.getStatusCode() == org.springframework.http.HttpStatus.CONFLICT) {
        throw new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT,
            "Username or email is already taken!",
            exception);
      }
      throw new UserServiceException(exception.getMessage(), exception);
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
  }
}
