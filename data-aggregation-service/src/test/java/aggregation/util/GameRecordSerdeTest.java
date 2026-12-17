package aggregation.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import aggregation.dto.GameRecord;
import java.util.Map;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serializer;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordSerde}: the stream serde round-trips records through JSON, is
 * null-safe for tombstones and fails loudly on malformed payloads.
 */
class GameRecordSerdeTest {

  private static final String TOPIC = "testTopic";

  private static final String GAME_TITLE = "TICTACTOE";

  private static final String GAME_MODE = "MULTIPLAYER";

  private static final String USER_ID = "userId";

  private static final String ENDPOINT = "endpoint";

  private static final String STATUS = "SUCCESS";

  private static final String MALFORMED_JSON = "{\"gameTitle\":";

  @Test
  void testRoundTripsARecordThroughTheSerde() {

    GameRecordSerde gameRecordSerde = new GameRecordSerde();
    Serializer<GameRecord> serializer = gameRecordSerde.serializer();
    Deserializer<GameRecord> deserializer = gameRecordSerde.deserializer();

    byte[] serializedRecord = serializer.serialize(TOPIC, gameRecord());
    GameRecord restoredRecord = deserializer.deserialize(TOPIC, serializedRecord);

    GameTitle restoredTitle = restoredRecord.getGameTitle();
    assertThat(restoredTitle).isEqualTo(GameTitle.TICTACTOE);

    GameMode restoredMode = restoredRecord.getGameMode();
    assertThat(restoredMode).isEqualTo(GameMode.MULTIPLAYER);

    String restoredUserId = restoredRecord.getUserId();
    assertThat(restoredUserId).isEqualTo(USER_ID);

    String restoredEndpoint = restoredRecord.getEndpoint();
    assertThat(restoredEndpoint).isEqualTo(ENDPOINT);

    String restoredStatus = restoredRecord.getStatus();
    assertThat(restoredStatus).isEqualTo(STATUS);
  }

  @Test
  void testDeserializingNullReturnsNull() {

    GameRecordSerde gameRecordSerde = new GameRecordSerde();
    Deserializer<GameRecord> deserializer = gameRecordSerde.deserializer();

    GameRecord restoredRecord = deserializer.deserialize(TOPIC, null);

    assertThat(restoredRecord).isNull();
  }

  @Test
  void testDeserializingMalformedBytesThrows() {

    GameRecordSerde gameRecordSerde = new GameRecordSerde();
    Deserializer<GameRecord> deserializer = gameRecordSerde.deserializer();
    byte[] malformedBytes = MALFORMED_JSON.getBytes();

    assertThatThrownBy(() -> deserializer.deserialize(TOPIC, malformedBytes))
        .isInstanceOf(RuntimeException.class);
  }

  @Test
  void testConfigureAndCloseAreNoOps() {

    GameRecordSerde gameRecordSerde = new GameRecordSerde();

    gameRecordSerde.configure(Map.of(), false);
    gameRecordSerde.close();

    assertThat(gameRecordSerde).isNotNull();
  }

  /**
   * Builds a fully populated game record.
   */
  private static GameRecord gameRecord() {

    GameRecord gameRecord = new GameRecord();
    gameRecord.setGameTitle(GameTitle.TICTACTOE);
    gameRecord.setGameMode(GameMode.MULTIPLAYER);
    gameRecord.setUserId(USER_ID);
    gameRecord.setEndpoint(ENDPOINT);
    gameRecord.setStatus(STATUS);
    return gameRecord;
  }
}
