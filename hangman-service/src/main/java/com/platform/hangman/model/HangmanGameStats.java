package com.platform.hangman.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import java.time.LocalDate;
import lombok.Data;
import org.hibernate.annotations.GenericGenerator;

/**
 * The statistics of one finished hangman game: when it ran, how many wrong tries it took, whether
 * the word was found and the recorded result.
 */
@Entity
@Data
public class HangmanGameStats {

  /** The database identifier of the stats row, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "game_stats_id")
  private String id;

  /** Whether the player revealed the whole word before running out of tries. */
  @Column private boolean isWordFound;

  /** The number of wrong tries the player made. */
  @Column private int wrongTries;

  /** The date the game started. */
  @Column private LocalDate gameStart;

  /** The date the game ended, set when the result is recorded. */
  @Column private LocalDate gameEnd;

  /** The name of the {@link com.platform.hangman.util.GameStatus} outcome of the game. */
  @Column private String gameResult;

  /** The id of the game these stats belong to, mapped read-only from the join column. */
  @Column(name = "game_id", insertable = false, updatable = false)
  private String gameId;

  /**
   * The game these stats belong to. Never serialized to clients, and never cascaded: the game
   * is persisted before its stats, and deleting stats must not delete the game (CODE-04).
   * Deleting a game removes its stats via the database foreign key.
   */
  // DB-05: LAZY - never serialized and only read inside service transactions
  // (RankServiceImpl.saveRank); EAGER cost one extra query per stats row.
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "game_id", referencedColumnName = "game_id")
  @JsonIgnore
  private HangmanGame game;
}
