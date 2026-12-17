package aggregation.util;

import static org.assertj.core.api.Assertions.assertThat;

import aggregation.dto.GameRecord;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordSerializer}: the Kafka value serializer writes game records as
 * their JSON wire form.
 */
class GameRecordSerializerTest {

  private static final String TOPIC = "testTopic";

  private static final String USER_ID = "userId";

  private static final String ENDPOINT = "endpoint";

  private static final String STATUS = "SUCCESS";

  private static final String EXPECTED_TITLE_JSON = "\"gameTitle\":\"TICTACTOE\"";

  private static final String EXPECTED_MODE_JSON = "\"gameMode\":\"MULTIPLAYER\"";

  private static final String EXPECTED_USER_ID_JSON = "\"userId\":\"userId\"";

  @Test
  void testSerializesTheRecordToItsJsonForm() {

    GameRecordSerializer gameRecordSerializer = new GameRecordSerializer();

    byte[] serializedRecord = gameRecordSerializer.serialize(TOPIC, gameRecord());

    String serializedJson = new String(serializedRecord, StandardCharsets.UTF_8);
    assertThat(serializedJson).contains(EXPECTED_TITLE_JSON);
    assertThat(serializedJson).contains(EXPECTED_MODE_JSON);
    assertThat(serializedJson).contains(EXPECTED_USER_ID_JSON);
    assertThat(serializedJson).contains(ENDPOINT);
    assertThat(serializedJson).contains(STATUS);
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
