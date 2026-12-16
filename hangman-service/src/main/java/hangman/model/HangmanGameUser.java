//package tictactoe.model;
//
//import java.io.Serializable;
//
//import jakarta.persistence.Column;
//import jakarta.persistence.Entity;
//import jakarta.persistence.Id;
//import jakarta.persistence.JoinColumn;
//import jakarta.persistence.ManyToOne;
//import jakarta.persistence.MapsId;
//import jakarta.persistence.Table;
//
//import lombok.AllArgsConstructor;
//import lombok.Getter;
//import lombok.RequiredArgsConstructor;
//import lombok.Setter;
//
//@Entity
//@Table(name = "tictactoe_game_user")
//@Setter
//@Getter
//@AllArgsConstructor
//@RequiredArgsConstructor
//public class TicTacToeGameUser implements Serializable {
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
//}

package hangman.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "hangman_game_user")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class HangmanGameUser {
	
	@EmbeddedId
	private HangmanGameUserId hangmanGameUserId;

}


