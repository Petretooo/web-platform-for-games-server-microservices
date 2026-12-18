package hangman.dto;

import lombok.Data;

/**
 * The payload of the check-game and make-try relay messages: the room state and the try that was
 * made, travelling together over the relay channel.
 */
@Data
public class GameRoomDto {

  /** The current state of the room. */
  private GameRoomInfoDto gameRoomInfoDto;

  /** The try that was made in the room. */
  private GameRoomTryDto gameRoomTryDto;
}
