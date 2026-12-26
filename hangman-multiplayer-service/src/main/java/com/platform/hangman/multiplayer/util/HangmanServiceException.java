package com.platform.hangman.multiplayer.util;

/**
 * Raised when the hangman game service cannot be reached or fails a room lookup or game check.
 */
public class HangmanServiceException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception over the upstream failure message.
   *
   * @param message the message describing the upstream failure
   */
  public HangmanServiceException(String message) {
    super(message);
  }

  /**
   * Constructs the exception carrying the failure message and the underlying cause.
   *
   * @param message the message describing why the upstream call failed
   * @param cause the underlying failure
   */
  public HangmanServiceException(String message, Throwable cause) {
    super(message, cause);
  }
}
