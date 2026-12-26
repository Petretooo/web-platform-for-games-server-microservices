package com.platform.dotsandboxes.service.multiplayer;

import com.platform.dotsandboxes.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.model.GameRoom;

/**
 * The move check of the dots-and-boxes multiplayer: a move is validated against the
 * server-side room, applied to the board and the outcome (turn, boxes, winner) is reported.
 */
@FunctionalInterface
public interface DotsAndBoxesMultiplayerService {

  /**
   * Checks one edge move against the server-side truth of the room: the move is rejected with
   * {@code tryAgain} when the room, the sender or the position is invalid or when it is not the
   * sender's turn; otherwise the move is applied and the board state is reported.
   *
   * @param room the room the move is relayed for
   * @param message the edge move sent by the player
   * @return the outcome of the checked move
   */
  DotsAndBoxesResultDto validateTry(GameRoom room, DotsAndBoxesDto message);
}
