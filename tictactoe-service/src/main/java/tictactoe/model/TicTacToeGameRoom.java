package tictactoe.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.GenericGenerator;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tictactoe_game_room")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class TicTacToeGameRoom {
	
	@Id
	@GeneratedValue(generator = "UUID")
	@GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
	@Column
	@JsonProperty
	private String gameRoomId;
	
	@Column
	@JsonProperty
	private String gameRoomName;
	
	@Column
	@JsonProperty
	private String gameTitle;
	
	@Column
	@JsonProperty
	private boolean active;
	
	@OneToOne(fetch = FetchType.EAGER, optional = false, cascade = CascadeType.ALL)
	@JoinColumn(name = "game_id", referencedColumnName = "game_id")
	@JsonIgnore 
	private TicTacToeGame game;

	@Column(name = "first_user_id")
	@JsonProperty
	private String firstUser;
	
	@Column
	@JsonProperty
	private String firstUserSymbol;
	
	@Column(name = "second_user_id")
	@JsonProperty
	private String secondUser;
	
	@Column
	@JsonProperty
	private String secondUserSymbol;

}
