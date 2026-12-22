package com.platform.hangman.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.platform.hangman.dto.GameRecord;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRecordSerializer}: a record round-trips through the serializer and the
 * deserializer back to the same record, keeping every field through the wire.
 */
class GameRecordSerializerTest {

  private static final String TOPIC = "hangmanStatsDataTopic";

  private static final String USER_ID = "user-id";

  private static final String ENDPOINT = "/api/v1/hangman/rooms/create";

  private static final String STATUS = "SUCCESS";

  private final GameRecordSerializer serializer = new GameRecordSerializer();

  private final GameRecordDeserializer deserializer = new GameRecordDeserializer();

  @Test
  void shouldSerializeRoundTripTheRecord() {

    GameRecord record =
        new GameRecord(GameTitle.HANGMAN, GameMode.SINGLEPLAYER, USER_ID, ENDPOINT, STATUS);

    byte[] recordBytes = serializer.serialize(TOPIC, record);

    GameRecord deserializedRecord = deserializer.deserialize(TOPIC, recordBytes);
    assertEquals(record, deserializedRecord);
    assertEquals(GameTitle.HANGMAN, deserializedRecord.getGameTitle());
    assertEquals(GameMode.SINGLEPLAYER, deserializedRecord.getGameMode());
    assertEquals(USER_ID, deserializedRecord.getUserId());
    assertEquals(ENDPOINT, deserializedRecord.getEndpoint());
    assertEquals(STATUS, deserializedRecord.getStatus());
  }
}
