package com.platform.common.event;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The versioned event envelope shared by every Kafka producer and the data-aggregation consumer
 * (EVT-02). Every {@code GameRecord} carries one envelope alongside its payload fields; the
 * envelope is the only part of the wire shape that is versioned, so payload fields can evolve
 * additively while consumers can still tell which envelope version they are reading.
 *
 * <p>Envelope fields:
 *
 * <ul>
 *   <li>{@code eventId} — unique per published event (UUID); two publishes of the same logical
 *       fact get different ids, so consumers can deduplicate on it.
 *   <li>{@code type} — stable event type, e.g. {@code game.record.created}.
 *   <li>{@code schemaVersion} — envelope version; {@link #CURRENT_SCHEMA_VERSION} is the only
 *       version producers emit and the only one consumers accept. A record without an envelope is
 *       a legacy version-1 record (see the aggregation {@code LegacyGameRecordAdapter}).
 *   <li>{@code aggregateId} — the stable game/room key the event is about (the created room or
 *       game id), never a user name or other PII.
 *   <li>{@code occurredAt} — ISO-8601 UTC instant the event occurred, as a string so plain
 *       Jackson mappers without a Java-time module can round-trip it.
 *   <li>{@code correlationId} — id of the root event of the causal chain; a root event correlates
 *       with itself.
 *   <li>{@code causationId} — id of the event that directly caused this one, {@code null} for
 *       root events.
 * </ul>
 *
 * <p>The envelope carries ids and timestamps only — no usernames, emails or other PII. The
 * human-readable contract lives in {@code docs/EVENT-ENVELOPE-CONTRACT.md}.
 */
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class EventEnvelope {

  /** The envelope schema version every producer currently emits. */
  public static final int CURRENT_SCHEMA_VERSION = 1;

  /** Event type for the stats record published when a game or game room is created. */
  public static final String TYPE_GAME_RECORD_CREATED = "game.record.created";

  /** Event type for the SUCCESS/FAILURE status record the aggregation service reports back. */
  public static final String TYPE_AGGREGATION_STATUS = "aggregation.status";

  /** Unique id of this event. */
  private String eventId;

  /** Stable event type. */
  private String type;

  /** Envelope schema version. */
  private int schemaVersion;

  /** Stable game/room key the event is about. */
  private String aggregateId;

  /** ISO-8601 UTC instant the event occurred. */
  private String occurredAt;

  /** Id of the root event of the causal chain. */
  private String correlationId;

  /** Id of the directly causing event, or {@code null} for root events. */
  private String causationId;

  /**
   * Creates a root event envelope for the given type and aggregate: a fresh unique {@code
   * eventId}, {@code correlationId} equal to that id, no causation, and {@code occurredAt} set
   * to now.
   *
   * @param type the stable event type
   * @param aggregateId the stable game/room key the event is about
   * @return the new envelope
   * @throws IllegalArgumentException if {@code type} or {@code aggregateId} is blank
   */
  public static EventEnvelope create(String type, String aggregateId) {
    return create(type, aggregateId, null, null);
  }

  /**
   * Creates an envelope for the given type and aggregate, optionally caused by another event.
   *
   * @param type the stable event type
   * @param aggregateId the stable game/room key the event is about
   * @param correlationId id of the root event of the causal chain; defaults to the new {@code
   *     eventId} when {@code null}
   * @param causationId id of the directly causing event, or {@code null} for root events
   * @return the new envelope
   * @throws IllegalArgumentException if {@code type} or {@code aggregateId} is blank
   */
  public static EventEnvelope create(
      String type, String aggregateId, String correlationId, String causationId) {
    if (type == null || type.isBlank()) {
      throw new IllegalArgumentException("event type must not be blank");
    }
    if (aggregateId == null || aggregateId.isBlank()) {
      throw new IllegalArgumentException("aggregateId must not be blank");
    }
    String eventId = UUID.randomUUID().toString();
    return new EventEnvelope(
        eventId,
        type,
        CURRENT_SCHEMA_VERSION,
        aggregateId,
        Instant.now().toString(),
        correlationId == null ? eventId : correlationId,
        causationId);
  }

  /**
   * Whether the given schema version can be consumed: versions from 1 up to {@link
   * #CURRENT_SCHEMA_VERSION}. Future versions are rejected rather than silently misread.
   *
   * @param schemaVersion the version to check
   * @return true when the version is supported
   */
  public static boolean isSupported(int schemaVersion) {
    return schemaVersion >= 1 && schemaVersion <= CURRENT_SCHEMA_VERSION;
  }

  /**
   * Whether this envelope is at the current schema version.
   *
   * @return true when {@code schemaVersion} equals {@link #CURRENT_SCHEMA_VERSION}
   */
  @JsonIgnore
  public boolean isCurrentVersion() {
    return schemaVersion == CURRENT_SCHEMA_VERSION;
  }
}
