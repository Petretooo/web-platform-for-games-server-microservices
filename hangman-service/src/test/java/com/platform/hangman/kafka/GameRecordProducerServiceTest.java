package com.platform.hangman.kafka;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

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

    GameRecord record = captureSentRecord();
    assertEquals(GameTitle.HANGMAN, record.getGameTitle());
    assertEquals(GameMode.SINGLEPLAYER, record.getGameMode());
    assertNull(record.getUserId());
    assertEquals(ENDPOINT, record.getEndpoint());
    assertEquals(SUCCESS_STATUS, record.getStatus());
  }

  @Test
  void shouldSendMultiplayerRecord() {

    gameRecordProducerService.sendGameRecord(ENDPOINT, GameMode.MULTIPLAYER);

    GameRecord record = captureSentRecord();
    assertEquals(GameTitle.HANGMAN, record.getGameTitle());
    assertEquals(GameMode.MULTIPLAYER, record.getGameMode());
    assertEquals(SUCCESS_STATUS, record.getStatus());
  }

  private GameRecord captureSentRecord() {

    ArgumentCaptor<GameRecord> recordCaptor = ArgumentCaptor.forClass(GameRecord.class);
    verify(kafkaTemplate).send(eq(TOPIC), eq(RECORD_KEY), recordCaptor.capture());
    return recordCaptor.getValue();
  }
}
