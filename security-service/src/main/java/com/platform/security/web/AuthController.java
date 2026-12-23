package com.platform.security.web;

import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.JwtResponse;
import com.platform.security.dto.response.ResponseMessage;
import com.platform.security.service.AuthService;
import com.platform.security.service.SignUpOutcome;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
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

/**
 * The authentication surface of the platform, under {@code /api/v1/auth}: issuing tokens
 * (sign-in), registering accounts (sign-up) and reporting the current identity. The endpoints
 * stay thin — the authentication service performs the authentication, the registration and the
 * context lookup.
 */
@CrossOrigin(origins = "*", maxAge = AuthController.CROSS_ORIGIN_MAX_AGE_SECONDS)
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Sign-in, sign-up and current identity")
public class AuthController {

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
  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  /**
   * Issues a platform JWT for the login form (sign-in).
   *
   * @param loginRequest the username and password pair sent by the client
   * @param request the current HTTP request, used to locate the session
   * @param response the current HTTP response, used to write the session cookie
   * @return the 200 response carrying the JWT response
   */
  @Operation(summary = "Issues a platform JWT for the login form (sign-in)")
  @SecurityRequirements
  @PostMapping("/tokens")
  public ResponseEntity<JwtResponse> issueToken(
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
  @Operation(
      summary =
          "Registers the sign-up form through the user service and reports the outcome: a free username")
  @SecurityRequirements
  @PostMapping("/registrations")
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
   * Returns the username of the currently authenticated principal.
   *
   * @return the 200 response carrying the current username
   * @throws ResponseStatusException with 401 when no principal is authenticated
   */
  @Operation(summary = "Returns the username of the currently authenticated principal")
  @GetMapping("/me")
  public ResponseEntity<String> getCurrentUser() {

    String username = authService.getCurrentUsername();
    if (username == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No authenticated user");
    }
    return ResponseEntity.ok(username);
  }
}
