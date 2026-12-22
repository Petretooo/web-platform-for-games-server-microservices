package com.platform.tictactoe.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/**
 * The payload joining or leaving a room: which room and which player.
 */
@Setter
@Getter
public class TicTacToePlayerDto {

  /**
   * The id of the room the player acts in.
   */
  @NotBlank String gameRoomId;

  /**
   * The id of the player joining or leaving the room.
   */
  @NotBlank String userId;
}
