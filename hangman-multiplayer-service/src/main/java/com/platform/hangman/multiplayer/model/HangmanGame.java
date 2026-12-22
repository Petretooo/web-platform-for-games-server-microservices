package com.platform.hangman.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The hangman game state as reported by the hangman game service: the played word in its hidden
 * and revealed forms, the try counter, the symbol set and the occupying users.
 */
@Setter
@Getter
@NoArgsConstructor
public class HangmanGame {

  /**
   * The identifier of the game.
   */
  @JsonProperty private String id;

  /**
   * The number of tries played so far.
   */
  @JsonProperty private int numberTries;

  /**
   * The word being played, in clear text.
   */
  @JsonProperty private String currentWord;

  /**
   * The word being played with the unguessed letters hidden.
   */
  @JsonProperty private char[] hiddenWord;

  /**
   * The letters of the word as symbols. Wire contract: deserialized under the capitalized
   * "Characters" key.
   */
  @JsonProperty private Set<Symbol> characters;

  /**
   * The users occupying the game.
   */
  @JsonProperty private Set<HangmanGameUser> users;

  /**
   * The statistics of the game, when the game service reports them.
   */
  @JsonProperty private HangmanGameStats gameStats;

  /**
   * Constructs the game state over the values deserialized from the game service.
   *
   * @param id the identifier of the game
   * @param numberTries the number of tries played so far
   * @param currentWord the word being played, in clear text
   * @param hiddenWord the word being played with the unguessed letters hidden
   * @param characters the letters of the word as symbols
   * @param users the users occupying the game
   * @param gameStats the statistics of the game, when reported
   */
  @JsonCreator
  public HangmanGame(
      @JsonProperty("id") String id,
      @JsonProperty("numberTries") int numberTries,
      @JsonProperty("currentWord") String currentWord,
      @JsonProperty("hiddenWord") char[] hiddenWord,
      @JsonProperty("Characters") Set<Symbol> characters,
      @JsonProperty("users") Set<HangmanGameUser> users,
      @JsonProperty("gameStats") HangmanGameStats gameStats) {

    this.id = id;
    this.numberTries = numberTries;
    this.currentWord = currentWord;
    this.hiddenWord = hiddenWord;
    this.characters = characters;
    this.users = users;
    this.gameStats = gameStats;
  }
}
