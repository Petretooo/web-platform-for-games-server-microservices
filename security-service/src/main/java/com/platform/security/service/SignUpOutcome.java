package com.platform.security.service;

/**
 * The outcome of one sign-up attempt: the user was created, or the chosen username is already
 * taken.
 */
public enum SignUpOutcome {

  /**
   * The user was registered successfully.
   */
  SUCCESS,

  /**
   * The username is already taken; the registration was refused.
   */
  USERNAME_TAKEN
}
