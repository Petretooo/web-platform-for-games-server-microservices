package com.platform.hangman.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * One accepted try persisted for idempotency (GAME-14): the room snapshot produced by the first
 * submission of a {@code moveId} is stored verbatim, so a retry with the same id returns the
 * same snapshot instead of applying the try twice. The unique constraint on
 * {@code (gameRoomId, moveId)} makes the store itself race-safe.
 */
@Entity
@Table(
    name = "accepted_move",
    uniqueConstraints =
        @UniqueConstraint(
            name = "accepted_move_room_move_unique",
            columnNames = {"gameRoomId", "moveId"}))
@Setter
@Getter
@NoArgsConstructor
public class AcceptedMove {

  /** The id of the stored command. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column(name = "accepted_move_id")
  private String id;

  /** The room the try was played in. */
  @Column(name = "game_room_id", nullable = false, length = 36)
  private String gameRoomId;

  /** The client-generated idempotency key of the try. */
  @Column(name = "move_id", nullable = false, length = 100)
  private String moveId;

  /** The id of the player who submitted the try. */
  @Column(name = "sender_id", length = 36)
  private String senderId;

  /** The serialized room snapshot returned for the first submission. */
  @Column(name = "result_json", nullable = false, columnDefinition = "TEXT")
  private String resultJson;

  /** The room version produced by the try. */
  @Column(name = "resulting_version", nullable = false)
  private long resultingVersion;
}
