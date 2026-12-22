package com.platform.tictactoe.util;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.tictactoe.dto.GameRecord;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordSerializer}: a record round-trips to the same JSON the
 * deserializer reads back, and the record keeps every field through the wire.
 */
class GameRecordSerializerTest {

  private static final String TOPIC = "ticTacToeStatsDataTopic";

  private static final String USER_ID = "user-1";

  private static final String ENDPOINT = "/api/v1/tictactoe/rooms/create";

  private static final String STATUS = "SUCCESS";

  private final GameRecordSerializer serializer = new GameRecordSerializer();

  private final GameRecordDeserializer deserializer = new GameRecordDeserializer();

  @Test
  void testSerializeRoundTripsTheRecord() {

    GameRecord record =
        new GameRecord(GameTitle.TICTACTOE, GameMode.MULTIPLAYER, USER_ID, ENDPOINT, STATUS);

    byte[] recordBytes = serializer.serialize(TOPIC, record);

    GameRecord deserializedRecord = deserializer.deserialize(TOPIC, recordBytes);
    assertThat(deserializedRecord).isEqualTo(record);
    assertThat(deserializedRecord.getGameTitle()).isEqualTo(GameTitle.TICTACTOE);
    assertThat(deserializedRecord.getGameMode()).isEqualTo(GameMode.MULTIPLAYER);
    assertThat(deserializedRecord.getUserId()).isEqualTo(USER_ID);
    assertThat(deserializedRecord.getEndpoint()).isEqualTo(ENDPOINT);
    assertThat(deserializedRecord.getStatus()).isEqualTo(STATUS);
  }
}
