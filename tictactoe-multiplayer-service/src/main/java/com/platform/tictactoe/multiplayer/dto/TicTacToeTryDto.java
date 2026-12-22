package com.platform.tictactoe.multiplayer.dto;

import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The request posted to the tictactoe game service's game check: the room carrying the current
 * game state together with the try played in it.
 */
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeTryDto {

  /**
   * The room carrying the current game state.
   */
  private TicTacToeGameRoom room;

  /**
   * The try played in the room.
   */
  private TicTacToeDto message;
}
