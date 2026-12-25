package com.platform.tictactoe.model;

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
import jakarta.persistence.Table;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;
import org.springframework.hateoas.RepresentationModel;

/**
 * One standalone tic-tac-toe game. The HATEOAS {@link RepresentationModel} base is part of the
 * wire contract: the entity serializes with its HATEOAS shape and must keep extending it.
 */
@Entity
@Table(name = "tictactoe_game")
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeGame extends RepresentationModel<TicTacToeGame> {

  /**
   * The board of a fresh game: nine empty cells.
   */
  public static final String EMPTY_BOARD = ".........";

  /**
   * The id of the game.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "game_id")
  @JsonProperty
  private String id;

  /**
   * The username of the winner; null while the game is undecided.
   */
  @Column @JsonProperty private String winnerUsername;

  // P1 fix: server-authoritative board state ('.' = empty cell). The board
  // used to live only on the client and was shipped with every move, so any
  // client could fabricate a winning position. Column added by Flyway V1.0.3
  // with a matching NOT NULL DEFAULT.

  /**
   * The authoritative board of nine cells; '.' marks an empty square.
   */
  @Column(nullable = false, length = 9)
  @JsonProperty
  private String board = EMPTY_BOARD;

  /**
   * The authoritative game version (GAME-14): bumped by every accepted move. Clients send the
   * version they played against as {@code expectedVersion}; a stale value is rejected with the
   * current version so the client can resync instead of overwriting a newer board.
   */
  @Column(nullable = false)
  @JsonProperty
  private long version;

  /**
   * The users playing the game; never serialized.
   */
  // Persisted and merged with the game, but never removed through it: deleting a game
  // removes its join rows via the database foreign key (CODE-04).
  @OneToMany(
      cascade = {CascadeType.PERSIST, CascadeType.MERGE},
      fetch = FetchType.EAGER)
  @JoinColumn(name = "game_id")
  @JsonIgnore
  private Set<TicTacToeGameUser> users;
}
