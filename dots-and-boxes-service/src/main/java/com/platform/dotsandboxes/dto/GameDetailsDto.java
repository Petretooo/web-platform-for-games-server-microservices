package com.platform.dotsandboxes.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The full board state of one game: every box and every edge with its render data, plus the winner
 * once the game is decided.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GameDetailsDto {

  /**
   * The id of the game the details belong to.
   */
  private String gameId;

  /**
   * The username of the winner, null while the game runs.
   */
  private String winnerUsername;

  /**
   * The state of every box of the board.
   */
  private List<BoxDetailsDto> boxDetails;

  /**
   * The state of every edge of the board in render order.
   */
  private List<EdgeDetailsDto> edges;

  /**
   * The size of the board rendered by the clients.
   */
  private int gameSize;

  /**
   * The authoritative room version (GAME-14); clients adopt it on resync and reject older
   * snapshots and broadcasts (RT-03).
   */
  private long gameVersion;
}
