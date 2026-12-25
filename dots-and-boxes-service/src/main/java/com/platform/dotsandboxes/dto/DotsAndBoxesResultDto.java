package com.platform.dotsandboxes.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The outcome of one checked move: whether it was accepted, whether the room is decided and the
 * full board state after the move.
 */
@Setter
@Getter
@NoArgsConstructor
public class DotsAndBoxesResultDto {

  /**
   * The id of the player who sent the checked move.
   */
  private String senderId;

  /**
   * The id of the winner once the room is decided, null while the game runs.
   */
  private String winnerId;

  /**
   * The id of the loser once the room is decided, null while the game runs.
   */
  private String loserId;

  /**
   * The full board state after the move, null when the move was rejected.
   */
  private GameDetailsDto gameDetails;

  /**
   * Whether the client should ask for another move: the move was rejected, or the mover keeps the
   * turn after completing a box.
   */
  private boolean tryAgain;

  /**
   * Whether the room ended in a draw (both players own the same number of boxes).
   */
  private boolean isDraw;

  /** GAME-14: the idempotency key of the move this result answers, echoed for retry matching. */
  private String moveId;

  /** GAME-14: the authoritative room version after this move (or the current version on rejection). */
  private long gameVersion;
}
