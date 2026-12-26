package com.platform.tictactoe.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The game inside a room: its identifier and the winner username, deserialized from the tictactoe
 * game service's room responses.
 */
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeGame {

  /**
   * The identifier of the game.
   */
  private String id;

  /**
   * The username of the game's winner, once decided.
   */
  private String winnerUsername;

  /**
   * The users playing the game; transient for Java serialization, part of the JSON wire contract.
   */
  private transient Set<TicTacToeGameUser> users;

  /**
   * Constructs the game deserialized from the game service's JSON.
   *
   * @param id the identifier of the game
   * @param winnerUsername the username of the winner, once decided
   * @param users the users playing the game
   */
  @JsonCreator
  public TicTacToeGame(
      @JsonProperty("id") String id,
      @JsonProperty("winnerUsername") String winnerUsername,
      @JsonProperty("users") Set<TicTacToeGameUser> users) {
    this.id = id;
    this.winnerUsername = winnerUsername;
    this.users = copySet(users);
  }

  private static <T> Set<T> copySet(Set<T> value) {

    return value == null ? null : new java.util.HashSet<>(value);
  }
}
