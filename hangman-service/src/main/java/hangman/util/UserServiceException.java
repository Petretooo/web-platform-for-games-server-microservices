package hangman.util;

/**
 * Thrown when the hangman service cannot reach the user service (for example to resolve a player
 * by username or id) while serving a request.
 */
public class UserServiceException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception with the failure message of the user service call.
   *
   * @param message the message describing why the user service could not be reached
   */
  public UserServiceException(String message) {
    super(message);
  }
}
