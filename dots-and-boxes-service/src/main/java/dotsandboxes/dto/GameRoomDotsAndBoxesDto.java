package dotsandboxes.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The payload creating a room: its display name and the id of the player creating it.
 */
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class GameRoomDotsAndBoxesDto {

  /**
   * The display name of the room to create.
   */
  private String gameRoomName;

  /**
   * The id of the player creating the room.
   */
  private String firstUserId;
}
