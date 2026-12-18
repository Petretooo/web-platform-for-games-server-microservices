package dotsandboxes.dto;

import dotsandboxes.utils.GameRoomStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The message a player sends through the room: the edge move to apply and the status of the
 * message.
 */
@Setter
@Getter
@NoArgsConstructor
public class DotsAndBoxesDto {

  /**
   * The id of the player sending the message.
   */
  private String senderId;

  /**
   * The edge move in the "A1-B2" format: the from-dot, the separator and the to-dot.
   */
  private String message;

  /**
   * The status carried by the room message.
   */
  private GameRoomStatus status;
}
