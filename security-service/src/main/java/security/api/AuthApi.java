package security.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import security.dto.request.LoginForm;
import security.dto.request.SignUpForm;
import security.dto.response.JwtResponse;
import security.dto.response.ResponseMessage;
import security.service.AuthService;
import security.service.SignUpOutcome;

/**
 * The authentication surface of the platform: sign-in issues the platform JWT, sign-up creates the
 * user through the user service, and the context endpoint reports the current username. The
 * endpoints stay thin — the authentication service performs the authentication, the registration
 * and the context lookup.
 */
@CrossOrigin(origins = "*", maxAge = AuthApi.CROSS_ORIGIN_MAX_AGE_SECONDS)
@RestController
@RequestMapping("/api/auth")
public class AuthApi {

  /**
   * The CORS preflight cache duration in seconds for the auth endpoints. Wire contract: the browser
   * clients cache the preflight for this long; must not change.
   */
  static final long CROSS_ORIGIN_MAX_AGE_SECONDS = 3600L;

  /**
   * The message template reporting a successful registration; the username fills the placeholder.
   * Wire contract: the client shows this exact text; must not change.
   */
  static final String USER_REGISTERED_MESSAGE_TEMPLATE = "User %s is registered successfully!";

  /**
   * The message refusing a registration whose username is already taken. Wire contract: the client
   * shows this exact text; must not change.
   */
  static final String USERNAME_TAKEN_MESSAGE = "Fail -> Username is already taken!";

  /**
   * The service authenticating sign-ins, registering sign-ups and reading the context.
   */
  private final AuthService authService;

  /**
   * Constructs the controller over the authentication service.
   *
   * @param authService the service authenticating, registering and reading the context
   */
  public AuthApi(AuthService authService) {
    this.authService = authService;
  }

  /**
   * Authenticates the login form and returns the platform JWT for the authenticated user.
   *
   * @param loginRequest the username and password pair sent by the client
   * @param request the current HTTP request, used to locate the session
   * @param response the current HTTP response, used to write the session cookie
   * @return the 200 response carrying the JWT response
   */
  @PostMapping("/signin")
  public ResponseEntity<JwtResponse> authenticateUser(
      @Valid @RequestBody LoginForm loginRequest,
      HttpServletRequest request,
      HttpServletResponse response) {

    JwtResponse jwtResponse = authService.authenticateUser(loginRequest, request, response);
    return ResponseEntity.ok(jwtResponse);
  }

  /**
   * Registers the sign-up form through the user service and reports the outcome: a free username
   * registers with a 200, a taken username is refused with a 409 conflict (API-02: the
   * {@code ProblemDetail} error model, not a 400 message body).
   *
   * @param signUpRequest the username, email and password chosen at sign-up
   * @return the 200 response carrying the registration message
   * @throws ResponseStatusException with 409 when the username is already taken
   */
  @PostMapping("/signup")
  public ResponseEntity<ResponseMessage> registerUser(
      @Valid @RequestBody SignUpForm signUpRequest) {

    SignUpOutcome signUpOutcome = authService.registerUser(signUpRequest);

    boolean usernameTaken = signUpOutcome == SignUpOutcome.USERNAME_TAKEN;
    if (usernameTaken) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, USERNAME_TAKEN_MESSAGE);
    }

    String registeredMessage =
        String.format(USER_REGISTERED_MESSAGE_TEMPLATE, signUpRequest.username());
    return new ResponseEntity<>(new ResponseMessage(registeredMessage), HttpStatus.OK);
  }

  /**
   * Returns the username of the currently authenticated principal; a principal without user details
   * yields a 200 with an empty body.
   *
   * @param request the current HTTP request
   * @param response the current HTTP response
   * @return the 200 response carrying the current username, or an empty body
   */
  @GetMapping("/context/username")
  public ResponseEntity<String> getContextUser(
      HttpServletRequest request, HttpServletResponse response) {

    String username = authService.getCurrentUsername();
    return ResponseEntity.ok(username);
  }
}
