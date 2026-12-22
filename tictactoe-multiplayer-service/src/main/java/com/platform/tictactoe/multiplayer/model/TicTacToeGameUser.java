package com.platform.tictactoe.multiplayer.model;

// package tictactoe.model;
//
// import java.io.Serializable;
//
// import jakarta.persistence.Column;
// import jakarta.persistence.Entity;
// import jakarta.persistence.Id;
// import jakarta.persistence.JoinColumn;
// import jakarta.persistence.ManyToOne;
// import jakarta.persistence.MapsId;
// import jakarta.persistence.Table;
//
// import lombok.AllArgsConstructor;
// import lombok.Getter;
// import lombok.RequiredArgsConstructor;
// import lombok.Setter;
//
// @Entity
// @Table(name = "tictactoe_game_user")
// @Setter
// @Getter
// @AllArgsConstructor
// @RequiredArgsConstructor
// public class TicTacToeGameUser implements Serializable {
//
//	/**
//	 *
//	 */
//	private static final long serialVersionUID = -5062013106673579972L;
//
//	@Id
//	@MapsId
//	@ManyToOne
//	@JoinColumn(name = "game_id")
//	private TicTacToeGame game;
//
//	@Id
//	@Column
//	private String userId;
//
// }

import lombok.Getter;
import lombok.Setter;

/**
 * One user playing a tic-tac-toe game, identified by the composite game-and-user id.
 */
@Setter
@Getter
public class TicTacToeGameUser {

  /**
   * The composite id pairing the user with the game.
   */
  private TicTacToeGameUserId tictactoeGameUserId;

  /**
   * Constructs an empty game user, filled in by JSON deserialization.
   */
  public TicTacToeGameUser() {}

  /**
   * Constructs the game user over its composite id.
   *
   * @param tictactoeGameUserId the composite id pairing the user with the game
   */
  public TicTacToeGameUser(TicTacToeGameUserId tictactoeGameUserId) {
    this.tictactoeGameUserId = tictactoeGameUserId;
  }
}
