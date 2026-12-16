package hangman.model;

import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;

import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Setter
@Getter
@NoArgsConstructor
public class HangmanGame extends RepresentationModel<HangmanGame> {

	@Id
	@GeneratedValue(generator = "UUID")
	@GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
	@Column(name = "game_id")
	@JsonProperty
	private String id;
	@Column
	@JsonProperty
	private int numberTries;
	@Column
	// P0 fix: the answer must NEVER be serialized to clients - it used to leak
	// via every game/room payload (REST + STOMP relay). Win/lose evaluation is
	// server-side (HangmanMultiplayerServiceImpl.resultGame re-reads games from
	// the DB). Clients only ever see the masked hiddenWord.
	@JsonIgnore
	private String currentWord;
	@Column
	@JsonProperty
	private char[] hiddenWord;

	@OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	@JoinColumn(name = "game_id")
	@JsonProperty
	private Set<Symbol> characters;

	@OneToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
	@JoinColumn(name = "game_id")
	@JsonProperty
	private Set<HangmanGameUser> users;

	@OneToOne(mappedBy = "game")
	@JsonProperty
	private HangmanGameStats gameStats;

}
