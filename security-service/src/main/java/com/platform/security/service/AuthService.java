package com.platform.security.service;

import com.platform.security.dto.request.LoginForm;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.dto.response.CurrentUserResponse;
import com.platform.security.dto.response.JwtResponse;

/**
 * The authentication and registration operations of the platform: signing in issues the platform
 * JWT, signing up creates the user through the user service, and the current identity is readable
 * for the context endpoint. Authentication is stateless (SEC-08): no server-side session is
 * created or consulted - every request is authenticated from its Bearer token alone.
 */
public interface AuthService {

  /**
   * Authenticates the login form against the user details service and issues the platform JWT.
   * Stateless (SEC-08): the authentication lives only in the returned token, never in a session.
   *
   * @param loginRequest the username and password pair sent by the client
   * @return the JWT response carrying the token and the user identity
   */
  JwtResponse authenticateUser(LoginForm loginRequest);

  /**
   * Registers a new user through the user service unless the username is already taken.
   *
   * @param signUpRequest the username, email and password chosen at sign-up
   * @return the outcome of the registration attempt
   */
  SignUpOutcome registerUser(SignUpForm signUpRequest);

  /**
   * Returns the minimal current-user representation of the authenticated principal (SEC-12), or
   * null when the principal is not user details (e.g. an anonymous or remember-me token).
   *
   * @return the current user, or null when no user details are bound to the request
   */
  CurrentUserResponse getCurrentUser();
}
