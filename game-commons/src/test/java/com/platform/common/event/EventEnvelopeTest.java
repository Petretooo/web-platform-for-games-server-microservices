package com.platform.common.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Contract tests for {@link EventEnvelope} (EVT-02): factory envelopes carry unique ids, the
 * current schema version and a parseable timestamp; blank type/aggregate is rejected; future
 * schema versions are unsupported; and the envelope round-trips through a plain Jackson mapper
 * (the one the Kafka serializers use, with no Java-time module).
 */
class EventEnvelopeTest {

  private static final String TYPE = EventEnvelope.TYPE_GAME_RECORD_CREATED;

  private static final String AGGREGATE_ID = "room-42";

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void createGeneratesUniqueIdsAtTheCurrentVersion() {

    EventEnvelope first = EventEnvelope.create(TYPE, AGGREGATE_ID);
    EventEnvelope second = EventEnvelope.create(TYPE, AGGREGATE_ID);

    assertThat(first.getEventId()).isNotBlank();
    assertThat(second.getEventId()).isNotBlank();
    assertThat(first.getEventId()).isNotEqualTo(second.getEventId());
    assertThat(first.getType()).isEqualTo(TYPE);
    assertThat(first.getSchemaVersion()).isEqualTo(EventEnvelope.CURRENT_SCHEMA_VERSION);
    assertThat(first.isCurrentVersion()).isTrue();
    assertThat(first.getAggregateId()).isEqualTo(AGGREGATE_ID);
    assertThat(first.getCorrelationId()).isEqualTo(first.getEventId());
    assertThat(first.getCausationId()).isNull();
    assertThat(Instant.parse(first.getOccurredAt())).isNotNull();
  }

  @Test
  void createWithCausationKeepsTheGivenCorrelationAndCausation() {

    EventEnvelope envelope = EventEnvelope.create(TYPE, AGGREGATE_ID, "root-event", "parent-event");

    assertThat(envelope.getCorrelationId()).isEqualTo("root-event");
    assertThat(envelope.getCausationId()).isEqualTo("parent-event");
    assertThat(envelope.getEventId()).isNotEqualTo("root-event");
  }

  @Test
  void createRejectsBlankTypeAndAggregateId() {

    assertThatThrownBy(() -> EventEnvelope.create("", AGGREGATE_ID))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> EventEnvelope.create(TYPE, "  "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> EventEnvelope.create(null, AGGREGATE_ID))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void isSupportedAcceptsOnlyVersionsUpToTheCurrentOne() {

    assertThat(EventEnvelope.isSupported(1)).isTrue();
    assertThat(EventEnvelope.isSupported(0)).isFalse();
    assertThat(EventEnvelope.isSupported(EventEnvelope.CURRENT_SCHEMA_VERSION + 1)).isFalse();
  }

  @Test
  void envelopeRoundTripsThroughAPlainJacksonMapper() throws Exception {

    EventEnvelope envelope = EventEnvelope.create(TYPE, AGGREGATE_ID, "root", "parent");

    String json = objectMapper.writeValueAsString(envelope);
    EventEnvelope roundTrip = objectMapper.readValue(json, EventEnvelope.class);

    assertThat(roundTrip).isEqualTo(envelope);
    assertThat(json).contains("\"eventId\"");
    assertThat(json).contains("\"schemaVersion\":1");
    assertThat(json).contains("\"aggregateId\":\"" + AGGREGATE_ID + "\"");
  }
}
