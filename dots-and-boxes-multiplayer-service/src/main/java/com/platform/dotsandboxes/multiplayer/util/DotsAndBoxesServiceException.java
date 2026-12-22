package com.platform.dotsandboxes.multiplayer.util;

/**
 * Raised when the dots-and-boxes game service cannot be reached or fails a request made on behalf
 * of a WebSocket client.
 */
public class DotsAndBoxesServiceException extends RuntimeException {

  /**
   * Serial version UID of the exception.
   */
  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception carrying the failure message of the upstream call.
   *
   * @param message the message describing the upstream failure
   */
  public DotsAndBoxesServiceException(String message) {
    super(message);
  }
}
