package dotsandboxes.dto;

import dotsandboxes.model.GameRoom;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The payload of a checked move: the room the move is played in and the move message itself.
 */
@Data
@NoArgsConstructor
public class DotsAndBoxesTryDto {

  /**
   * The room the move is played in.
   */
  private GameRoom room;

  /**
   * The edge move message sent by the player.
   */
  private DotsAndBoxesDto message;
}
