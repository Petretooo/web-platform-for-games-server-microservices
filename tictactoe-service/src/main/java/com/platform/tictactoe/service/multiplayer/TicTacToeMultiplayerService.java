package com.platform.tictactoe.service.multiplayer;

import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.model.TicTacToeGameRoom;

/**
 * The contract for the multiplayer game check: validating a played move against the server-side
 * truth, applying it and reporting the authoritative result.
 */
@FunctionalInterface
public interface TicTacToeMultiplayerService {

  /**
   * Checks one played move: the room and its board are re-read from the database, the move is
   * validated (membership, full room, valid board, turn, format, free square), applied to the
   * server-side board when valid, and the result reports who won or whether the board is full. A
   * rejected move is reported with {@code tryAgain} set and leaves the board untouched.
   *
   * @param room the room the move was played in, used to identify the room to load
   * @param message the move received from the client
   * @return the authoritative result of the checked move
   */
  TicTacToeResultDto validateTry(TicTacToeGameRoom room, TicTacToeDto message);
}
