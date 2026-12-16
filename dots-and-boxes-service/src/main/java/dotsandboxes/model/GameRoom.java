package dotsandboxes.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

import org.hibernate.annotations.GenericGenerator;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Setter
@Getter
@NoArgsConstructor
public class GameRoom {
	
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
	private Game game;

	@Column(name = "first_user_id")
	@JsonProperty
	private String firstUser;

	@Column
	@JsonProperty
	private String firstUserSymbol;
	
	@Column
	@JsonProperty
	private int firstUserScore;

	@Column(name = "second_user_id")
	@JsonProperty
	private String secondUser;

	@Column
	@JsonProperty
	private String secondUserSymbol;
	
	@Column
	@JsonProperty
	private int secondUserScore;

	// P1 fix: server-enforced turn order (see Flyway V1.0.9). The first player
	// starts once the room is full; completing a box keeps the turn; a normal
	// move passes it to the opponent. NULL = unassigned (legacy rooms).
	@Column(name = "current_turn_user_id")
	@JsonProperty
	private String currentTurnUserId;
}
