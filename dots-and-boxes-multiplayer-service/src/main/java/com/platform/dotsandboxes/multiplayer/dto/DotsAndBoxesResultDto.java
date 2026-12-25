package com.platform.dotsandboxes.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The result of one game try, broadcast back to the room: who played, who won or lost, the details
 * of the game the try belongs to and whether another try may follow.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DotsAndBoxesResultDto {

  /**
   * The id of the user the result is sent for.
   */
  private String senderId;

  /**
   * The id of the winner, when the try decided the game.
   */
  private String winnerId;

  /**
   * The id of the loser, when the try decided the game.
   */
  private String loserId;

  /**
   * The details of the game the try belongs to, when the game service reports them.
   */
  private GameDetailsDto gameDetails;

  /**
   * True when another try may follow the current one.
   */
  private boolean tryAgain;

  /**
   * True when the try ended the game in a draw.
   */
  private boolean isDraw;

  /** GAME-14: the idempotency key of the move this result answers, echoed for retry matching. */
  private String moveId;

  /** GAME-14: the authoritative room version after this move (or the current version on rejection). */
  private long gameVersion;
}
