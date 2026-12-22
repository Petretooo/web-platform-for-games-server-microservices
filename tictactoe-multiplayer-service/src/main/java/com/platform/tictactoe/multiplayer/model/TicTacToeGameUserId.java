package com.platform.tictactoe.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * The composite key pairing a user with the tic-tac-toe game they play.
 */
@Setter
@Getter
public class TicTacToeGameUserId implements Serializable {

  /**
   * Serial version UID of the composite key.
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
   * Constructs the composite key deserialized from JSON.
   *
   * @param gameId the identifier of the game
   * @param userId the identifier of the user
   */
  @JsonCreator
  public TicTacToeGameUserId(
      @JsonProperty("gameId") String gameId, @JsonProperty("userId") String userId) {
    this.gameId = gameId;
    this.userId = userId;
  }
}
