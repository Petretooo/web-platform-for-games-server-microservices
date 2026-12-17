package multiplayer.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import multiplayer.model.GameRoom;

/**
 * The request posted to the dots-and-boxes game service's game check: the room carrying the
 * current game state together with the try played in it.
 */
@Setter
@Getter
@NoArgsConstructor
public class DotsAndBoxesTryDto {

  /**
   * The room carrying the current game state.
   */
  private GameRoom room;

  /**
   * The try played in the room.
   */
  private DotsAndBoxesDto message;
}
