package com.platform.hangman.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The statistics of one hangman game as reported by the hangman game service: the outcome, the
 * wrong tries and the time span of the game.
 */
@Setter
@Getter
@NoArgsConstructor
public class HangmanGameStats {

  /**
   * The identifier of the statistics record.
   */
  private String id;

  /**
   * True when the played word was found.
   */
  private boolean isWordFound;

  /**
   * The number of wrong tries played.
   */
  private int wrongTries;

  /**
   * The date the game started.
   */
  private LocalDate gameStart;

  /**
   * The date the game ended.
   */
  private LocalDate gameEnd;

  /**
   * The result of the game.
   */
  private String gameResult;

  /**
   * The identifier of the game the statistics belong to.
   */
  private String gameId;

  /**
   * The game the statistics belong to, when the game service reports it.
   */
  private HangmanGame game;

  /**
   * Constructs the statistics over the values deserialized from the game service.
   *
   * @param id the identifier of the statistics record
   * @param isWordFound true when the played word was found
   * @param wrongTries the number of wrong tries played
   * @param gameStart the date the game started
   * @param gameEnd the date the game ended
   * @param gameResult the result of the game
   * @param gameId the identifier of the game the statistics belong to
   * @param game the game the statistics belong to, when reported
   */
  @JsonCreator
  public HangmanGameStats(
      @JsonProperty("id") String id,
      @JsonProperty("isWordFound") boolean isWordFound,
      @JsonProperty("wrongTries") int wrongTries,
      @JsonProperty("gameStart") LocalDate gameStart,
      @JsonProperty("gameEnd") LocalDate gameEnd,
      @JsonProperty("gameResult") String gameResult,
      @JsonProperty("gameId") String gameId,
      @JsonProperty("game") HangmanGame game) {

    this.id = id;
    this.isWordFound = isWordFound;
    this.wrongTries = wrongTries;
    this.gameStart = gameStart;
    this.gameEnd = gameEnd;
    this.gameResult = gameResult;
    this.gameId = gameId;
    this.game = game;
  }
}
