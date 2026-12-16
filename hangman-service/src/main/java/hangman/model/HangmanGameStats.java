package hangman.model;

import java.time.LocalDate;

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

import lombok.Data;

@Entity
@Data
public class HangmanGameStats {

	@Id
	@GeneratedValue(generator = "UUID")
	@GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
    @Column(name = "game_stats_id")
	private String id;
	@Column
	private boolean isWordFound;
	@Column
	private int wrongTries;
	@Column
	private LocalDate gameStart;
	@Column
	private LocalDate gameEnd;
	@Column
	private String gameResult;
	@Column(name = "game_id", insertable = false, updatable = false)
	private String gameId;
	@OneToOne(fetch = FetchType.EAGER, optional = false, cascade = CascadeType.ALL)
	@JoinColumn(name = "game_id", referencedColumnName = "game_id")
	@JsonIgnore
	private HangmanGame game;
	
}
