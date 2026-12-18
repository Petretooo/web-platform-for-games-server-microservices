package dotsandboxes.utils;

/**
 * The error raised when the user service could not be reached or failed to answer.
 */
public class UserServiceException extends RuntimeException {

  /**
   * The serialization version id of the exception.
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
}
