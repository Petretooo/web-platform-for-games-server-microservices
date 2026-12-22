package com.platform.dotsandboxes.multiplayer.model;

import lombok.Getter;
import lombok.Setter;

/**
 * One user playing a dots-and-boxes game, identified by the composite game-and-user id.
 */
@Setter
@Getter
public class GameUser {

  /**
   * The composite id pairing the user with the game.
   */
  private GameUserId dotsAndBoxesGameUserId;

  /**
   * Constructs an empty game user, filled in by JSON deserialization.
   */
  public GameUser() {}

  /**
   * Constructs the game user over its composite id.
   *
   * @param dotsAndBoxesGameUserId the composite id pairing the user with the game
   */
  public GameUser(GameUserId dotsAndBoxesGameUserId) {
    this.dotsAndBoxesGameUserId = dotsAndBoxesGameUserId;
  }
}
