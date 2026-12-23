package com.platform.security.web;

import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.CurrentUserResponse;
import com.platform.security.dto.response.JwtResponse;
import com.platform.security.dto.response.ResponseMessage;
import com.platform.security.service.AuthRateLimiter;
import com.platform.security.service.AuthService;
import com.platform.security.service.SignUpOutcome;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Sign-in, sign-up and current identity")
public class AuthController {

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
   * The per-IP rate limiter throttling sign-in and sign-up attempts (SEC-11).
   */
  private final AuthRateLimiter rateLimiter;

  /**
   * Constructs the controller over the authentication service.
   *
   * @param authService the service authenticating, registering and reading the context
   * @param rateLimiter the per-IP rate limiter for the credential endpoints
   */
  public AuthController(AuthService authService, AuthRateLimiter rateLimiter) {
    this.authService = authService;
    this.rateLimiter = rateLimiter;
  }

  /**
   * Issues a platform JWT for the login form (sign-in). Stateless (SEC-08): the response carries
   * the token and nothing else - no session cookie is set.
   *
   * @param loginRequest the username and password pair sent by the client
   * @return the 200 response carrying the JWT response
   */
  @Operation(summary = "Issues a platform JWT for the login form (sign-in)")
  @SecurityRequirements
  @PostMapping("/tokens")
  public ResponseEntity<JwtResponse> issueToken(
      @Valid @RequestBody LoginForm loginRequest, HttpServletRequest request) {

    if (!rateLimiter.tryLogin(request.getRemoteAddr())) {
      throw new ResponseStatusException(
          HttpStatus.TOO_MANY_REQUESTS, "Too many sign-in attempts. Try again later.");
    }
    JwtResponse jwtResponse = authService.authenticateUser(loginRequest);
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
      @Valid @RequestBody SignUpForm signUpRequest, HttpServletRequest request) {

    if (!rateLimiter.trySignup(request.getRemoteAddr())) {
      throw new ResponseStatusException(
          HttpStatus.TOO_MANY_REQUESTS, "Too many sign-up attempts. Try again later.");
    }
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
   * Returns the minimal current-user representation (id, username, authorities) of the currently
   * authenticated principal (SEC-12).
   *
   * @return the 200 response carrying the current user
   * @throws ResponseStatusException with 401 when no principal is authenticated
   */
  @Operation(summary = "Returns the minimal current-user representation")
  @GetMapping("/me")
  public ResponseEntity<CurrentUserResponse> getCurrentUser() {

    CurrentUserResponse currentUser = authService.getCurrentUser();
    if (currentUser == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No authenticated user");
    }
    return ResponseEntity.ok(currentUser);
  }
}
