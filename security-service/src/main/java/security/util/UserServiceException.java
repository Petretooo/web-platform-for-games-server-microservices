package security.util;

/**
 * The failure of a call to the user service: the message of the underlying failure is carried
 * through unchanged.
 */
public class UserServiceException extends RuntimeException {

  /**
   * The version id of the serializable exception.
   */
  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception carrying the message of the underlying failure.
   *
   * @param message the message of the underlying failure
   */
  public UserServiceException(String message) {
    super(message);
  }
}
