package com.platform.hangman.kafka;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.platform.hangman.dto.GameRecord;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.GameTitle;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link StatusListener}: a FAILURE status aborts the service with the fixed error,
 * every other status is acknowledged without a side effect.
 */
class StatusListenerTest {

  private static final String TOPIC = "dataAggregationDataTopic";

  private static final int PARTITION = 0;

  private static final long OFFSET = 0L;

  private static final String RECORD_KEY = "HANGMAN";

  private static final String ENDPOINT = "/api/v1/hangman/rooms/create";

  private static final String STATUS_SUCCESS = "SUCCESS";

  private static final String STATUS_FAILURE = "FAILURE";

  private static final String STATUS_UNKNOWN = "UNKNOWN";

  private static final String FAILURE_MESSAGE = "Data processing failed!";

  private final StatusListener statusListener = new StatusListener();

  @Test
  void shouldAcknowledgeSuccessStatusWithoutASideEffect() {

    ConsumerRecord<String, GameRecord> record = buildRecord(STATUS_SUCCESS);

    assertDoesNotThrow(() -> statusListener.receiveStatusUpdate(record));
  }

  @Test
  void shouldAcknowledgeUnknownStatusWithoutASideEffect() {

    ConsumerRecord<String, GameRecord> record = buildRecord(STATUS_UNKNOWN);

    assertDoesNotThrow(() -> statusListener.receiveStatusUpdate(record));
  }

  @Test
  void shouldAbortTheServiceOnFailureStatus() {

    ConsumerRecord<String, GameRecord> record = buildRecord(STATUS_FAILURE);

    IllegalAccessError error =
        assertThrows(IllegalAccessError.class, () -> statusListener.receiveStatusUpdate(record));
    assertEquals(FAILURE_MESSAGE, error.getMessage());
  }

  private ConsumerRecord<String, GameRecord> buildRecord(String status) {

    GameRecord gameRecord =
        new GameRecord(GameTitle.HANGMAN, GameMode.MULTIPLAYER, null, ENDPOINT, status);
    return new ConsumerRecord<>(TOPIC, PARTITION, OFFSET, RECORD_KEY, gameRecord);
  }
}
