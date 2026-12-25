package com.platform.hangman.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * The completion ledger of one finished hangman game (GAME-15): the single record that a game's
 * result, rank/stat deltas and completion event were applied exactly once.
 *
 * <p>The row is written in the same transaction as the game stats, user stats and ranking update,
 * so an injected failure anywhere rolls the whole completion back. The {@code game_id} unique
 * constraint makes a replay a no-op instead of a second application. The row doubles as the
 * transactional outbox entry for the completion event: {@code eventPayload} carries the event and
 * {@code published} tracks whether a downstream projection (data aggregation, ratings) has
 * consumed it yet. Projections must consume this outbox, never re-derive completion from the
 * stats tables.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class GameCompletion {

  /** The database identifier of the completion row, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "completion_id")
  private String id;

  /** The id of the finished game; unique, so one game completes at most once. */
  @Column(name = "game_id", nullable = false, unique = true)
  private String gameId;

  /** The name of the {@link com.platform.hangman.util.GameStatus} outcome of the game. */
  @Column(nullable = false)
  private String status;

  /** The score earned by the player, or null when the game earned no score. */
  @Column private Integer score;

  /** When the completion was recorded. */
  @Column(nullable = false)
  private LocalDateTime completedAt;

  /** The completion event payload, published to downstream projections from the outbox. */
  @Column(name = "event_payload", nullable = false, columnDefinition = "TEXT")
  private String eventPayload;

  /** Whether a downstream projection has consumed this completion event yet. */
  @Column(nullable = false)
  private boolean published;
}
