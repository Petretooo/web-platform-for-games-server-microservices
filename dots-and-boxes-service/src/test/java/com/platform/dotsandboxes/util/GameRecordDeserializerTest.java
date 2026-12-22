package com.platform.dotsandboxes.util;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordDeserializer}: malformed JSON is reported as a Kafka
 * serialization error carrying the fixed message.
 */
class GameRecordDeserializerTest {

  private static final String TOPIC = "dotsAndBoxesStatsDataTopic";

  private static final String MALFORMED_JSON = "{not-json";

  private static final String ERROR_MESSAGE = "Error deserializing GameRecord";

  private final GameRecordDeserializer deserializer = new GameRecordDeserializer();

  @Test
  void testMalformedJsonIsReportedAsSerializationException() {

    byte[] malformedBytes = MALFORMED_JSON.getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> deserializer.deserialize(TOPIC, malformedBytes))
        .isInstanceOf(SerializationException.class)
        .hasMessage(ERROR_MESSAGE);
  }
}
