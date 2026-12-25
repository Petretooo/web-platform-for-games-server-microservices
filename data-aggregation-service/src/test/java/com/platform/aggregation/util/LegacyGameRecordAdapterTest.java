package com.platform.aggregation.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.aggregation.dto.GameRecord;
import com.platform.common.event.EventEnvelope;
import org.junit.jupiter.api.Test;

/**
 * Contract tests for the EVT-02 legacy adapter: pre-envelope records are normalized to the
 * current version without losing payload fields, enveloped records keep their envelope, and
 * future envelope versions are rejected instead of misread.
 */
class LegacyGameRecordAdapterTest {

  private static final String LEGACY_JSON =
      "{\"gameTitle\":\"TICTACTOE\",\"gameMode\":\"MULTIPLAYER\",\"userId\":null,"
          + "\"endpoint\":\"/api/v1/tictactoe/rooms/create\",\"status\":\"SUCCESS\"}";

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void legacyRecordWithoutEnvelopeGetsASynthesizedVersionOneEnvelope() throws Exception {

    GameRecord legacy = objectMapper.readValue(LEGACY_JSON, GameRecord.class);
    assertThat(legacy.getEnvelope()).isNull();

    GameRecord normalized = LegacyGameRecordAdapter.normalize(legacy);

    assertThat(normalized.getGameTitle()).isEqualTo(GameTitle.TICTACTOE);
    assertThat(normalized.getGameMode()).isEqualTo(GameMode.MULTIPLAYER);
    assertThat(normalized.getEndpoint()).isEqualTo("/api/v1/tictactoe/rooms/create");
    assertThat(normalized.getStatus()).isEqualTo("SUCCESS");
    EventEnvelope envelope = normalized.getEnvelope();
    assertThat(envelope).isNotNull();
    assertThat(envelope.getSchemaVersion()).isEqualTo(EventEnvelope.CURRENT_SCHEMA_VERSION);
    assertThat(envelope.getType()).isEqualTo(EventEnvelope.TYPE_GAME_RECORD_CREATED);
    assertThat(envelope.getAggregateId()).isEqualTo("TICTACTOE");
    assertThat(envelope.getEventId()).isNotBlank();
    assertThat(envelope.getCorrelationId()).isEqualTo(envelope.getEventId());
    assertThat(envelope.getOccurredAt()).isNotBlank();
  }

  @Test
  void deserializerNormalizesLegacyJsonBeforeTheTopologySeesIt() {

    GameRecord record =
        new GameRecordDeserializer().deserialize("ticTacToeStatsDataTopic", LEGACY_JSON.getBytes());

    assertThat(record.getEnvelope()).isNotNull();
    assertThat(record.getEnvelope().getSchemaVersion())
        .isEqualTo(EventEnvelope.CURRENT_SCHEMA_VERSION);
  }

  @Test
  void envelopedRecordKeepsItsEnvelopeThroughTheSerde() {

    GameRecord record = new GameRecord();
    record.setGameTitle(GameTitle.HANGMAN);
    record.setGameMode(GameMode.SINGLEPLAYER);
    record.setEnvelope(EventEnvelope.create(EventEnvelope.TYPE_GAME_RECORD_CREATED, "game-9"));

    GameRecordSerde serde = new GameRecordSerde();
    byte[] bytes = serde.serializer().serialize("hangmanStatsDataTopic", record);
    GameRecord restored = serde.deserializer().deserialize("hangmanStatsDataTopic", bytes);

    assertThat(restored.getEnvelope()).isEqualTo(record.getEnvelope());
    assertThat(restored.getEnvelope().getAggregateId()).isEqualTo("game-9");
  }

  @Test
  void envelopeWithoutSchemaVersionIsTreatedAsVersionOne() {

    GameRecord record = new GameRecord();
    EventEnvelope envelope = EventEnvelope.create(EventEnvelope.TYPE_GAME_RECORD_CREATED, "r-1");
    envelope.setSchemaVersion(0);
    record.setEnvelope(envelope);

    LegacyGameRecordAdapter.normalize(record);

    assertThat(record.getEnvelope().getSchemaVersion())
        .isEqualTo(EventEnvelope.CURRENT_SCHEMA_VERSION);
  }

  @Test
  void futureSchemaVersionIsRejected() {

    GameRecord record = new GameRecord();
    EventEnvelope envelope = EventEnvelope.create(EventEnvelope.TYPE_GAME_RECORD_CREATED, "r-1");
    envelope.setSchemaVersion(EventEnvelope.CURRENT_SCHEMA_VERSION + 1);
    record.setEnvelope(envelope);

    assertThatThrownBy(() -> LegacyGameRecordAdapter.normalize(record))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unsupported event envelope schemaVersion");
  }

  @Test
  void nullRecordStaysNull() {

    assertThat(LegacyGameRecordAdapter.normalize(null)).isNull();
  }
}
