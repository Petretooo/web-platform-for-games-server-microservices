package com.platform.hangman.kafka;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.platform.common.event.EventEnvelope;
import com.platform.hangman.dto.GameRecord;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.GameTitle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Unit tests for {@link GameRecordProducerService}: every published record carries the hangman
 * title, the given game mode, no user, the hit endpoint and the success status, and it is sent on
 * the hangman stats topic under the hangman key.
 */
class GameRecordProducerServiceTest {

  private static final String TOPIC = "hangmanStatsDataTopic";

  private static final String RECORD_KEY = "HANGMAN";

  private static final String ENDPOINT = "/api/v1/hangman/rooms/create";

  private static final String SUCCESS_STATUS = "SUCCESS";

  @Mock private KafkaTemplate<String, GameRecord> kafkaTemplate;

  private GameRecordProducerService gameRecordProducerService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    gameRecordProducerService = new GameRecordProducerService(kafkaTemplate);
  }

  @Test
  void shouldSendSingleplayerRecord() {

    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.SINGLEPLAYER);

    GameRecord record = captureSentRecord(RECORD_KEY);
    assertEquals(GameTitle.HANGMAN, record.getGameTitle());
    assertEquals(GameMode.SINGLEPLAYER, record.getGameMode());
    assertNull(record.getUserId());
    assertEquals(ENDPOINT, record.getEndpoint());
    assertEquals(SUCCESS_STATUS, record.getStatus());
  }

  @Test
  void shouldSendMultiplayerRecord() {

    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER);

    GameRecord record = captureSentRecord(RECORD_KEY);
    assertEquals(GameTitle.HANGMAN, record.getGameTitle());
    assertEquals(GameMode.MULTIPLAYER, record.getGameMode());
    assertEquals(SUCCESS_STATUS, record.getStatus());
  }

  @Test
  void shouldStampAVersionedEnvelopeWithTheAggregateId() {

    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER, "room-7");

    GameRecord record = captureSentRecord("room-7");
    EventEnvelope envelope = record.getEnvelope();
    assertEquals(EventEnvelope.TYPE_GAME_RECORD_CREATED, envelope.getType());
    assertEquals(EventEnvelope.CURRENT_SCHEMA_VERSION, envelope.getSchemaVersion());
    assertEquals("room-7", envelope.getAggregateId());
    assertEquals(envelope.getEventId(), envelope.getCorrelationId());
    assertNull(envelope.getCausationId());
    assertEquals(SUCCESS_STATUS, record.getStatus());
  }

  @Test
  void shouldGiveEveryPublishedRecordAUniqueEventId() {

    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER, "room-7");
    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER, "room-7");

    ArgumentCaptor<GameRecord> recordCaptor = ArgumentCaptor.forClass(GameRecord.class);
    verify(kafkaTemplate, times(2)).send(eq(TOPIC), eq("room-7"), recordCaptor.capture());
    GameRecord first = recordCaptor.getAllValues().get(0);
    GameRecord second = recordCaptor.getAllValues().get(1);

    assertEquals(first.getEnvelope().getEventId(), first.getEnvelope().getCorrelationId());
    assertNotEquals(first.getEnvelope().getEventId(), second.getEnvelope().getEventId());
  }

  @Test
  void shouldKeyRecordsByAggregateIdSoTheSameRoomStaysOrdered() {

    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER, "room-7");
    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER, "room-7");
    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER, "room-8");

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<GameRecord> recordCaptor = ArgumentCaptor.forClass(GameRecord.class);
    verify(kafkaTemplate, times(3)).send(eq(TOPIC), keyCaptor.capture(), recordCaptor.capture());

    // Same aggregate id -> same key -> same partition -> publish order preserved.
    assertEquals("room-7", keyCaptor.getAllValues().get(0));
    assertEquals("room-7", keyCaptor.getAllValues().get(1));
    assertEquals("room-8", keyCaptor.getAllValues().get(2));
  }

  private GameRecord captureSentRecord(String key) {

    ArgumentCaptor<GameRecord> recordCaptor = ArgumentCaptor.forClass(GameRecord.class);
    verify(kafkaTemplate).send(eq(TOPIC), eq(key), recordCaptor.capture());
    return recordCaptor.getValue();
  }
}
