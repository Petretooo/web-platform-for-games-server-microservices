package hangman.dto;

import lombok.Getter;
import lombok.Setter;

/**
 * The request body a player sends to join or leave a room: which room and which user.
 */
@Setter
@Getter
public class GameRoomPlayerDto {

  /** The id of the room the player acts on. */
  String gameRoomId;

  /** The id of the player acting on the room. */
  String userId;
}
