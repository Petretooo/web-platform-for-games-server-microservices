package com.platform.tictactoe.dto;

import com.platform.tictactoe.model.TicTacToeGameRoom;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The payload checking one played move: the room the move was played in and the move itself.
 */
@Data
@NoArgsConstructor
public class TicTacToeTryDto {

  /**
   * The room the move was played in; only its id is trusted.
   */
  @NotNull private TicTacToeGameRoom room;

  /**
   * The move message relayed by the room client.
   */
  @NotNull @Valid private TicTacToeDto message;
}
