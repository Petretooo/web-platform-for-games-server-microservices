package com.platform.hangman.util;

import com.platform.common.api.UpstreamServiceException;

/**
 * Thrown when the hangman service cannot reach the user service (for example to resolve a player by username or id) while serving a request. Extends the shared {@link UpstreamServiceException} so the
 * API error model (API-02) maps it to HTTP 503 Service Unavailable.
 */
public class UserServiceException extends UpstreamServiceException {

  /**
   * Serial version UID of the exception.
   */
  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception carrying the failure message of the user service call.
   *
   * @param message the message describing why the user service call failed
   */
  public UserServiceException(String message) {
    super(message);
  }

  /**
   * Constructs the exception carrying the failure message and the underlying cause.
   *
   * @param message the message describing why the upstream call failed
   * @param cause the underlying failure
   */
  public UserServiceException(String message, Throwable cause) {
    super(message, cause);
  }
}
