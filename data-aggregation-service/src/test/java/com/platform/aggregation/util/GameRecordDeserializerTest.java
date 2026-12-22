package com.platform.aggregation.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.aggregation.dto.GameRecord;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.common.errors.SerializationException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordDeserializer}: the Kafka value deserializer reads game records
 * from their JSON wire form and fails loudly on malformed payloads.
 */
class GameRecordDeserializerTest {

  private static final String TOPIC = "testTopic";

  private static final String GAME_RECORD_JSON =
      "{\"gameTitle\":\"TICTACTOE\",\"gameMode\":\"MULTIPLAYER\","
          + "\"userId\":\"userId\",\"endpoint\":\"endpoint\",\"status\":\"SUCCESS\"}";

  private static final String USER_ID = "userId";

  private static final String ENDPOINT = "endpoint";

  private static final String STATUS = "SUCCESS";

  private static final String MALFORMED_JSON = "not-a-record";

  @Test
  void testDeserializesTheJsonForm() {

    GameRecordDeserializer gameRecordDeserializer = new GameRecordDeserializer();
    byte[] serializedRecord = GAME_RECORD_JSON.getBytes(StandardCharsets.UTF_8);

    GameRecord gameRecord = gameRecordDeserializer.deserialize(TOPIC, serializedRecord);

    GameTitle gameTitle = gameRecord.getGameTitle();
    assertThat(gameTitle).isEqualTo(GameTitle.TICTACTOE);

    GameMode gameMode = gameRecord.getGameMode();
    assertThat(gameMode).isEqualTo(GameMode.MULTIPLAYER);

    String restoredUserId = gameRecord.getUserId();
    assertThat(restoredUserId).isEqualTo(USER_ID);

    String restoredEndpoint = gameRecord.getEndpoint();
    assertThat(restoredEndpoint).isEqualTo(ENDPOINT);

    String restoredStatus = gameRecord.getStatus();
    assertThat(restoredStatus).isEqualTo(STATUS);
  }

  @Test
  void testMalformedBytesRaiseASerializationException() {

    GameRecordDeserializer gameRecordDeserializer = new GameRecordDeserializer();
    byte[] malformedBytes = MALFORMED_JSON.getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> gameRecordDeserializer.deserialize(TOPIC, malformedBytes))
        .isInstanceOf(SerializationException.class);
  }
}
