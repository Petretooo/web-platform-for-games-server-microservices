package com.platform.security.util;

/**
 * Raised when a call to another platform service fails: the dependency
 * could not be reached or did not answer. Local copy of the shared
 * {@code com.platform.common.api.UpstreamServiceException} (this service
 * does not depend on game-commons); the local API error model (API-02)
 * maps it to HTTP 503 Service Unavailable.
 */
public class UpstreamServiceException extends RuntimeException {

  /**
   * Serial version UID of the exception.
   */
  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception carrying the failure message of the upstream call.
   *
   * @param message the message describing why the upstream call failed
   */
  public UpstreamServiceException(String message) {
    super(message);
  }

  /**
   * Constructs the exception carrying the failure message and the underlying cause.
   *
   * @param message the message describing why the upstream call failed
   * @param cause the underlying failure
   */
  public UpstreamServiceException(String message, Throwable cause) {
    super(message, cause);
  }
}
