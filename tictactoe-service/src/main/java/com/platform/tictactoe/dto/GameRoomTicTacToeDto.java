package com.platform.tictactoe.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The payload creating a tic-tac-toe game room.
 */
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class GameRoomTicTacToeDto {

  /**
   * The display name of the room to create.
   */
  @NotBlank
  @Size(max = 100)
  private String gameRoomName;

  /**
   * The user expected to take the first slot; carried on the wire but not read by this service.
   */
  @NotBlank private String firstUserId;
}
