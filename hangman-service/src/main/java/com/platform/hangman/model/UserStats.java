package com.platform.hangman.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.GenericGenerator;

/**
 * The per-user statistics of one solved word: the score earned and the word it came from.
 */
@Entity
@Data
@NoArgsConstructor
public class UserStats {

  /** The database identifier of the stats row, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "user_stats_id")
  private String id;

  /** The score earned for the solved word. */
  @Column private int score;

  /** The word that was solved. */
  @Column private String word;

  /**
   * The user id, mapped read-only from the same {@code user_id} column as {@link #userId} (legacy
   * mapping kept byte-identical to the schema).
   */
  @Column(name = "user_id", insertable = false, updatable = false)
  private String idUserStats;

  /** The user these stats belong to. */
  @Column(name = "user_id")
  private String userId;
}
