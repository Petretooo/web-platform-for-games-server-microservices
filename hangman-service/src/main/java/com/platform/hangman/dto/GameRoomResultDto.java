package com.platform.hangman.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The outcome payload broadcast to the players when a multiplayer match ends. Exactly one of the
 * three shapes is used: a draw, a single user running out of tries, or a winner/loser pair. The
 * {@code isDraw} flag serializes under the {@code draw} key (Lombok getter {@code isDraw()}).
 */
@Setter
@Getter
@NoArgsConstructor
public class GameRoomResultDto {

  /** The id of the user who ran out of tries, when the match ended that way. */
  private String userOutOfTriesId;

  /** The id of the winner, when the match ended with a winner. */
  private String winnerId;

  /** The id of the loser, when the match ended with a loser. */
  private String loserId;

  /** Whether the match ended in a draw. */
  private boolean isDraw;

  /**
   * True when the try was rejected (e.g. the room is already terminal, GAME-03):
   * no outcome was decided and no stats were saved. False for every decided outcome.
   */
  private boolean tryAgain;

  /** GAME-14: the idempotency key of the try this result answers, echoed for retry matching. */
  private String moveId;

  /** GAME-14: the authoritative room version at the time of this result (resync metadata). */
  private long gameVersion;

  /**
   * Constructs a draw result.
   *
   * @param isDraw whether the match is a draw
   */
  public GameRoomResultDto(boolean isDraw) {
    this.isDraw = isDraw;
  }

  /**
   * Constructs an out-of-tries result for a single user.
   *
   * @param userOutOfTriesId the id of the user who ran out of tries
   */
  public GameRoomResultDto(String userOutOfTriesId) {
    this.userOutOfTriesId = userOutOfTriesId;
  }

  /**
   * Constructs a winner/loser result; the match is never a draw in this shape.
   *
   * @param winnerId the id of the winner
   * @param loserId the id of the loser
   */
  public GameRoomResultDto(String winnerId, String loserId) {
    this.winnerId = winnerId;
    this.loserId = loserId;
    this.isDraw = false;
  }
}
