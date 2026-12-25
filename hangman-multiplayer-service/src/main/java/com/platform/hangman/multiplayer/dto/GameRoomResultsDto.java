package com.platform.hangman.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The result of one game try, broadcast back to the room: who ran out of tries, who won or lost,
 * and whether the game ended in a draw.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class GameRoomResultsDto {

  /**
   * The id of the user who ran out of tries.
   */
  private String userOutOfTriesId;

  /**
   * The id of the winner, when the try decided the game.
   */
  private String winnerId;

  /**
   * The id of the loser, when the try decided the game.
   */
  private String loserId;

  /**
   * True when the try ended the game in a draw.
   */
  private boolean isDraw;

  /**
   * True when the try was rejected (e.g. the room is already terminal, GAME-03): no outcome was
   * decided and no stats were saved. False for every decided outcome.
   */
  private boolean tryAgain;

  /** GAME-14: the idempotency key of the try this result answers, echoed for retry matching. */
  private String moveId;

  /** GAME-14: the authoritative room version at the time of this result (resync metadata). */
  private long gameVersion;
}
