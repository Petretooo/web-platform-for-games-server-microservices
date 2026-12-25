package com.platform.tictactoe.dto;

import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The authoritative result of one checked move: who played, who won, the server-side board and
 * whether the move was rejected. Wire contract: the {@code isDraw} field serializes under the
 * {@code draw} key — the key must not change.
 */
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeResultDto {

  /**
   * The user that played the checked move.
   */
  private String senderId;

  /**
   * The winner of the game; null while the game is undecided.
   */
  private String winnerId;

  /**
   * The loser of the game; null while the game is undecided.
   */
  private String loserId;

  /**
   * The authoritative board after the move; null entries mark empty squares.
   */
  private List<String> squares;

  /**
   * True when the move was rejected and must be played again.
   */
  private boolean tryAgain;

  /**
   * True when the board is full; serializes under the {@code draw} wire key.
   */
  private boolean isDraw;

  /** GAME-14: the idempotency key of the move this result answers, echoed for retry matching. */
  private String moveId;

  /** GAME-14: the authoritative game version after this move (or the current version on rejection). */
  private long gameVersion;
}
