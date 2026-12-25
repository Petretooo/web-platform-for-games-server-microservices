package com.platform.aggregation.util;

import com.platform.aggregation.dto.GameRecord;
import com.platform.common.event.EventEnvelope;
import java.util.UUID;

/**
 * The documented adapter for pre-EVT-02 records (EVT-02). Records published before the versioned
 * envelope existed carry no {@code envelope} field; this adapter normalizes them to the current
 * envelope version at consumption time so the streams topology only ever sees enveloped records.
 *
 * <p>Rules:
 *
 * <ul>
 *   <li>No envelope at all: a legacy version-1 record. A fresh envelope is synthesized with type
 *       {@code game.record.created}, the game title as {@code aggregateId} (the only stable key a
 *       legacy record carries), a generated {@code eventId} and {@code occurredAt} of receipt
 *       time. No payload field is changed.
 *   <li>Envelope present but {@code schemaVersion} missing (deserialized as 0): treated as
 *       version 1, the only version that existed before versioning.
 *   <li>Envelope with a {@code schemaVersion} above {@link
 *       EventEnvelope#CURRENT_SCHEMA_VERSION}: rejected with {@link IllegalArgumentException}
 *       instead of being silently misread; the record is not counted.
 *   <li>Missing {@code eventId}/{@code correlationId}/{@code occurredAt} on an otherwise valid
 *       envelope are filled in, so downstream deduplication always has an id to key on.
 * </ul>
 *
 * <p>Applied by {@link GameRecordDeserializer} and {@link GameRecordSerde} after JSON
 * deserialization, before any record reaches the topology.
 */
public final class LegacyGameRecordAdapter {

  private LegacyGameRecordAdapter() {}

  /**
   * Normalizes one deserialized record in place and returns it.
   *
   * @param record the record just read from the wire, or {@code null} for a tombstone
   * @return the same record, now carrying a supported envelope
   * @throws IllegalArgumentException if the envelope declares an unsupported schema version
   */
  public static GameRecord normalize(GameRecord record) {
    if (record == null) {
      return null;
    }
    EventEnvelope envelope = record.getEnvelope();
    if (envelope == null) {
      record.setEnvelope(legacyEnvelope(record));
      return record;
    }
    if (envelope.getSchemaVersion() == 0) {
      envelope.setSchemaVersion(EventEnvelope.CURRENT_SCHEMA_VERSION);
    }
    if (!EventEnvelope.isSupported(envelope.getSchemaVersion())) {
      throw new IllegalArgumentException(
          "Unsupported event envelope schemaVersion "
              + envelope.getSchemaVersion()
              + " (current: "
              + EventEnvelope.CURRENT_SCHEMA_VERSION
              + ")");
    }
    if (envelope.getEventId() == null || envelope.getEventId().isBlank()) {
      envelope.setEventId(UUID.randomUUID().toString());
    }
    if (envelope.getCorrelationId() == null || envelope.getCorrelationId().isBlank()) {
      envelope.setCorrelationId(envelope.getEventId());
    }
    if (envelope.getOccurredAt() == null || envelope.getOccurredAt().isBlank()) {
      envelope.setOccurredAt(java.time.Instant.now().toString());
    }
    return record;
  }

  private static EventEnvelope legacyEnvelope(GameRecord record) {
    String aggregateId = record.getGameTitle() == null ? "unknown" : record.getGameTitle().name();
    return EventEnvelope.create(EventEnvelope.TYPE_GAME_RECORD_CREATED, aggregateId);
  }
}
