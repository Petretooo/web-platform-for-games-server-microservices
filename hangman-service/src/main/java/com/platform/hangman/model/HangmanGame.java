package com.platform.hangman.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

/**
 * One running hangman game: the secret word, the masked view of it, the remaining tries and the
 * letters tried so far.
 *
 * <p>Security (P0 fix, preserved): the answer word is {@code @JsonIgnore}-d so it can never leak
 * through a REST or relay payload; win/lose evaluation re-reads the games from the database on the
 * server side. Clients only ever see the masked {@code hiddenWord}.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
public class HangmanGame extends RepresentationModel<HangmanGame> {

  /** The database identifier of the game, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "game_id")
  @JsonProperty
  private String id;

  /** The number of tries the player still has before the game is over. */
  @Column @JsonProperty private int numberTries;

  /**
   * The secret answer word. Never serialized to clients (P0 fix): it used to leak via every
   * game/room payload; win/lose evaluation is server-side only.
   */
  @Column @JsonIgnore private String currentWord;

  /** The masked view of the answer word, shown to the players. */
  @Column @JsonProperty private char[] hiddenWord;

  /**
   * The letters the player has tried so far. Persisted and merged with the game, but never
   * removed through it: deleting a game removes its symbols via the database foreign key
   * (CODE-04), so a JPA REMOVE cascade here would double-delete.
   */
  @OneToMany(
      cascade = {CascadeType.PERSIST, CascadeType.MERGE},
      fetch = FetchType.EAGER)
  @JoinColumn(name = "game_id")
  @JsonProperty
  private Set<Symbol> characters;

  /**
   * The users playing this game. Persisted and merged with the game, but never removed through
   * it: deleting a game removes its join rows via the database foreign key (CODE-04).
   */
  @OneToMany(
      cascade = {CascadeType.PERSIST, CascadeType.MERGE},
      fetch = FetchType.EAGER)
  @JoinColumn(name = "game_id")
  @JsonProperty
  private Set<HangmanGameUser> users;

  /** The statistics recorded for this game, if any. */
  @OneToOne(mappedBy = "game")
  @JsonProperty
  private HangmanGameStats gameStats;
}
