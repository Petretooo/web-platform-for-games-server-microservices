package com.platform.hangman.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One user occupying a hangman game, keyed by the composite game-user id.
 */
@Setter
@Getter
@NoArgsConstructor
public class HangmanGameUser {

  /**
   * The composite key identifying the user within the game.
   */
  private HangmanGameUserId hangmanGameUserId;

  /**
   * Constructs the game user over its composite key.
   *
   * @param hangmanGameUserId the composite key identifying the user within the game
   */
  @JsonCreator
  public HangmanGameUser(@JsonProperty("hangmanGameUserId") HangmanGameUserId hangmanGameUserId) {
    this.hangmanGameUserId = hangmanGameUserId;
  }
}
