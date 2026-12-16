package hangman.model;

import java.util.Set;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;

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
