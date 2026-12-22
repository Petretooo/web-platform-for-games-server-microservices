package com.platform.tictactoe.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * One join row linking a user to a game, keyed by the composite {@link TicTacToeGameUserId}.
 */
@Entity
@Table(name = "tictactoe_game_user")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class TicTacToeGameUser {

  /**
   * The composite key pairing the game with the user.
   */
  @EmbeddedId private TicTacToeGameUserId tictactoeGameUserId;
}
