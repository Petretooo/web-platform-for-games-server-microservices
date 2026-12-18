package hangman.dto;

import lombok.Data;

/**
 * The pairing of a room with the try that was made inside it, sent as one relay message.
 */
@Data
public class GameRoomTryInfoDto {

  /** The id of the room the try belongs to. */
  private String gameRoomId;

  /** The try that was made in the room. */
  private GameRoomTryDto gameRoomTryDto;
}
