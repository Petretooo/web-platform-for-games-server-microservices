package com.platform.hangman.model;

import com.platform.hangman.dto.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * One entry of the hangman leaderboard: a user, their score, the word they solved and the date the
 * score was earned.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Ranking {

  /** The database identifier of the rank entry, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "rank_id")
  private String id;

  /** The id of the user this rank entry belongs to. */
  @Column(name = "id_user_rank")
  private String idUserRank;

  /** The user this rank entry belongs to, resolved from the user service; not persisted. */
  private transient User user;

  /** The word the user solved to earn this score. */
  @Column private String word;

  /** The score the user earned. */
  @Column(name = "score")
  private int score;

  /** The date the score was earned. */
  @Column(name = "date_game")
  private LocalDate date;
}
