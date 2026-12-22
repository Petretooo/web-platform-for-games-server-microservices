package com.platform.hangman.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordDeserializer}: malformed JSON is reported as a Kafka serialization
 * error carrying the fixed message.
 */
class GameRecordDeserializerTest {

  private static final String TOPIC = "hangmanStatsDataTopic";

  private static final String MALFORMED_JSON = "{not-json";

  private static final String ERROR_MESSAGE = "Error deserializing GameRecord";

  private final GameRecordDeserializer deserializer = new GameRecordDeserializer();

  @Test
  void shouldRaiseSerializationExceptionForMalformedJson() {

    byte[] malformedBytes = MALFORMED_JSON.getBytes(StandardCharsets.UTF_8);

    SerializationException exception =
        assertThrows(
            SerializationException.class, () -> deserializer.deserialize(TOPIC, malformedBytes));
    assertEquals(ERROR_MESSAGE, exception.getMessage());
  }
}
