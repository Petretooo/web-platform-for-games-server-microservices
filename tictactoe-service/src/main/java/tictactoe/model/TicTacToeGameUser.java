package tictactoe.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tictactoe_game_user")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class TicTacToeGameUser {
	
	@EmbeddedId
	private TicTacToeGameUserId tictactoeGameUserId;

}


