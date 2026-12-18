package security.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.HashSet;
import java.util.Set;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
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
public class AuthServiceImpl implements AuthService {

  /**
   * The user service endpoint returning one user including the password hash. Wire contract: the
   * api-gateway blocks /api/v1/users/internal/** from outside; only this call and sign-in may
   * fetch password hashes.
   */
  static final String INTERNAL_USER_URL = "http://user-service/api/v1/users/internal/{username}";

  /**
   * The user service endpoint returning one user without the password hash. Wire contract: must
   * not change.
   */
  static final String USER_URL = "http://user-service/api/v1/users/{username}";

  /**
   * The user service endpoint creating a user. Wire contract: must not change.
   */
  static final String USERS_URL = "http://user-service/api/v1/users";

  /**
   * The manager authenticating the login form against the user details service.
   */
  private final AuthenticationManager authenticationManager;

  /**
   * The load-balanced template calling the user service.
   */
  private final RestTemplate restTemplate;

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
   * Constructs the authentication service over its collaborators.
   *
   * @param authenticationManager the manager authenticating login forms
   * @param restTemplate the template calling the user service
   * @param encoder the encoder hashing passwords before creation
   * @param jwtProvider the provider issuing the platform JWT
   * @param securityContextRepository the repository persisting contexts into sessions
   */
  public AuthServiceImpl(
      AuthenticationManager authenticationManager,
      RestTemplate restTemplate,
      PasswordEncoder encoder,
      JwtProvider jwtProvider,
      SessionSecurityContextRepository securityContextRepository) {
    this.authenticationManager = authenticationManager;
    this.restTemplate = restTemplate;
    this.encoder = encoder;
    this.jwtProvider = jwtProvider;
    this.securityContextRepository = securityContextRepository;
  }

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

  /**
   * Loads the user including the password hash from the user service's internal endpoint.
   *
   * @param username the username to look up
   * @return the user carrying the password hash
   */
  private User fetchInternalUser(String username) {

    User user;
    try {
      user = restTemplate.getForObject(INTERNAL_USER_URL, User.class, username);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
    return user;
  }

  /**
   * Looks up a user by username without fetching the password hash.
   *
   * @param username the username to look up
   * @return the existing user, or null when the username is free
   */
  private User lookupUser(String username) {

    User existingUser;
    try {
      existingUser = restTemplate.getForObject(USER_URL, User.class, username);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
    return existingUser;
  }

  /**
   * Creates the user through the user service.
   *
   * @param newUser the user to create
   */
  private void createUser(User newUser) {

    try {
      restTemplate.postForObject(USERS_URL, newUser, User.class);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
  }
}
