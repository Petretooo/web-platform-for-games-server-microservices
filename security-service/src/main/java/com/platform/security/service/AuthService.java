package com.platform.security.service;

import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.JwtResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The authentication and registration operations of the platform: signing in issues the platform
 * JWT, signing up creates the user through the user service, and the current session identity is
 * readable for the context endpoint.
 */
public interface AuthService {

  /**
   * Authenticates the login form against the user details service, stores the security context in
   * the session and issues the platform JWT.
   *
   * @param loginRequest the username and password pair sent by the client
   * @param request the current HTTP request, used to locate the session
   * @param response the current HTTP response, used to write the session cookie
   * @return the JWT response carrying the token and the user identity
   */
  JwtResponse authenticateUser(
      LoginForm loginRequest, HttpServletRequest request, HttpServletResponse response);

  /**
   * Registers a new user through the user service unless the username is already taken.
   *
   * @param signUpRequest the username, email and password chosen at sign-up
   * @return the outcome of the registration attempt
   */
  SignUpOutcome registerUser(SignUpForm signUpRequest);

  /**
   * Returns the username of the currently authenticated principal, or null when the principal is
   * not user details (e.g. an anonymous or remember-me token).
   *
   * @return the current username, or null when no user details are bound to the session
   */
  String getCurrentUsername();
}
