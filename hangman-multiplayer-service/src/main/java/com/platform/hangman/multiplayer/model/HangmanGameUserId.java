package com.platform.hangman.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The composite key identifying one user within one hangman game.
 */
@Setter
@Getter
@NoArgsConstructor
public class HangmanGameUserId implements Serializable {

  /**
   * The serialization version identifier of the composite key.
   */
  private static final long serialVersionUID = 1L;

  /**
   * The identifier of the game.
   */
  private String gameId;

  /**
   * The identifier of the user.
   */
  private String userId;

  /**
   * Constructs the composite key over the game and user ids.
   *
   * @param gameId the identifier of the game
   * @param userId the identifier of the user
   */
  @JsonCreator
  public HangmanGameUserId(
      @JsonProperty("gameId") String gameId, @JsonProperty("userId") String userId) {

    this.gameId = gameId;
    this.userId = userId;
  }
}
