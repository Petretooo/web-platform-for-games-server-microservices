package com.platform.tictactoe.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * The result of one game try, broadcast back to the room: who played, who won or lost, the
 * resulting board and whether another try may follow.
 */
@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class TicTacToeResultDto {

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
   * The board after the try, as square identifiers.
   */
  private List<String> squares;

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

  /** GAME-14: the authoritative game version after this move (or the current version on rejection). */
  private long gameVersion;

  /**
   * Constructs an empty result, filled in by the service before broadcasting.
   */
  public TicTacToeResultDto() {}

  /**
   * Constructs the result deserialized from the game service's JSON.
   *
   * @param senderId the id of the user the result is sent for
   * @param winnerId the id of the winner, when the try decided the game
   * @param loserId the id of the loser, when the try decided the game
   * @param squares the board after the try, as square identifiers
   * @param tryAgain true when another try may follow
   * @param isDraw true when the try ended in a draw
   */
  @JsonCreator
  public TicTacToeResultDto(
      @JsonProperty("senderId") String senderId,
      @JsonProperty("winnerId") String winnerId,
      @JsonProperty("loserId") String loserId,
      @JsonProperty("squares") List<String> squares,
      @JsonProperty("tryAgain") boolean tryAgain,
      // Wire key is "draw": the game service's isDraw field serializes under that name.
      @JsonProperty("draw") boolean isDraw,
      @JsonProperty("moveId") String moveId,
      @JsonProperty("gameVersion") long gameVersion) {
    this.senderId = senderId;
    this.winnerId = winnerId;
    this.loserId = loserId;
    this.squares = copyList(squares);
    this.tryAgain = tryAgain;
    this.isDraw = isDraw;
    this.moveId = moveId;
    this.gameVersion = gameVersion;
  }

  private static List<String> copyList(List<String> value) {

    return value == null ? null : new java.util.ArrayList<>(value);
  }
}
