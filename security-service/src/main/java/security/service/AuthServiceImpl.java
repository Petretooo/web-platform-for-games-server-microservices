package security.service;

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
import security.client.UserServiceClient;
import security.config.SessionSecurityContextRepository;
import security.dto.request.LoginForm;
import security.dto.request.SignUpForm;
import security.dto.response.JwtResponse;
import security.model.Role;
import security.model.User;
import security.service.jwt.JwtProvider;
import security.util.RoleEnum;
import security.util.UserServiceException;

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
                loginRequest.getUsername(), loginRequest.getPassword()));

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

    User existingUser = lookupUser(signUpRequest.getUsername());

    boolean usernameFree = existingUser == null;
    if (!usernameFree) {
      return SignUpOutcome.USERNAME_TAKEN;
    }

    User newUser =
        new User(
            signUpRequest.getUsername(),
            signUpRequest.getEmail(),
            encoder.encode(signUpRequest.getPassword()));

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
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
    return user;
  }

  private User lookupUser(String username) {

    User existingUser;
    try {
      existingUser = userServiceClient.findByUsername(username);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
    return existingUser;
  }

  private void createUser(User newUser) {

    try {
      userServiceClient.create(newUser);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
  }
}
