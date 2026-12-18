package security.dto.response;

import lombok.Getter;
import lombok.Setter;

/**
 * The message response: the single text reported back to the client, e.g. the registration
 * outcome.
 */
@Getter
@Setter
public class ResponseMessage {

  /**
   * The message text.
   */
  private String message;

  /**
   * Constructs the message response.
   *
   * @param message the message text reported to the client
   */
  public ResponseMessage(String message) {
    this.message = message;
  }
}
