package com.platform.dotsandboxes.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.platform.dotsandboxes.dto.GameRecord;
import com.platform.dotsandboxes.util.GameMode;
import com.platform.dotsandboxes.util.GameTitle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Unit tests for {@link GameRecordProducerService}: every endpoint hit publishes one record under
 * the fixed topic, the fixed record key and a SUCCESS record carrying the game title, the mode, an
 * empty user and the endpoint.
 */
@ExtendWith(MockitoExtension.class)
class GameRecordProducerServiceTest {

  private static final String TOPIC = "dotsAndBoxesStatsDataTopic";

  private static final String RECORD_KEY = "DOTSANDBOXES";

  private static final String ENDPOINT = "/api/v1/dots-and-boxes/rooms/create";

  private static final String STATUS = "SUCCESS";

  @Mock private KafkaTemplate<String, GameRecord> kafkaTemplate;

  @InjectMocks private GameRecordProducerService producerService;

  @Captor private ArgumentCaptor<GameRecord> gameRecordCaptor;

  @Test
  void testSendGameRecordPublishesTheRecordUnderTheFixedTopicAndKey() {

    producerService.sendGameRecord(ENDPOINT);

    verify(kafkaTemplate).send(eq(TOPIC), eq(RECORD_KEY), gameRecordCaptor.capture());
    assertThat(gameRecordCaptor.getValue().getEndpoint()).isEqualTo(ENDPOINT);
  }

  @Test
  void testSendGameRecordPublishesASuccessRecordForTheDotsAndBoxesGame() {

    producerService.sendGameRecord(ENDPOINT);

    verify(kafkaTemplate).send(eq(TOPIC), eq(RECORD_KEY), gameRecordCaptor.capture());

    GameRecord publishedRecord = gameRecordCaptor.getValue();
    assertThat(publishedRecord.getGameTitle()).isEqualTo(GameTitle.DOTSANDBOXES);
    assertThat(publishedRecord.getGameMode()).isEqualTo(GameMode.MULTIPLAYER);
    assertThat(publishedRecord.getUserId()).isNull();
    assertThat(publishedRecord.getEndpoint()).isEqualTo(ENDPOINT);
    assertThat(publishedRecord.getStatus()).isEqualTo(STATUS);
  }
}
