package tictactoe.model;

import java.util.Set;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
import javax.persistence.Table;

import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tictactoe_game")
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeGame extends RepresentationModel<TicTacToeGame> {

	public static final String EMPTY_BOARD = ".........";

	@Id
	@GeneratedValue(generator = "UUID")
	@GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
	@Column(name = "game_id")
	@JsonProperty
	private String id;
	
	@Column
	@JsonProperty
	private String winnerUsername;

	// P1 fix: server-authoritative board state ('.' = empty cell). The board
	// used to live only on the client and was shipped with every move, so any
	// client could fabricate a winning position. Column added by Flyway V1.0.3
	// with a matching NOT NULL DEFAULT.
	@Column(nullable = false, length = 9)
	@JsonProperty
	private String board = EMPTY_BOARD;

	@OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	@JoinColumn(name = "game_id")
	@JsonIgnore
	private Set<TicTacToeGameUser> users;

}
