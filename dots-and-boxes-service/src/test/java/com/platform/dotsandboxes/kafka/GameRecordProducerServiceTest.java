package com.platform.dotsandboxes.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.platform.common.event.EventEnvelope;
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

  @Test
  void testSendGameRecordStampsAVersionedEnvelopeWithTheAggregateId() {

    producerService.sendGameRecord(ENDPOINT, "room-1");

    verify(kafkaTemplate).send(eq(TOPIC), eq("room-1"), gameRecordCaptor.capture());

    EventEnvelope envelope = gameRecordCaptor.getValue().getEnvelope();
    assertThat(envelope.getType()).isEqualTo(EventEnvelope.TYPE_GAME_RECORD_CREATED);
    assertThat(envelope.getSchemaVersion()).isEqualTo(EventEnvelope.CURRENT_SCHEMA_VERSION);
    assertThat(envelope.getAggregateId()).isEqualTo("room-1");
    assertThat(envelope.getCorrelationId()).isEqualTo(envelope.getEventId());
    assertThat(envelope.getCausationId()).isNull();
  }

  @Test
  void testEveryPublishedRecordGetsAUniqueEventId() {

    producerService.sendGameRecord(ENDPOINT, "room-1");
    producerService.sendGameRecord(ENDPOINT, "room-1");

    verify(kafkaTemplate, times(2)).send(eq(TOPIC), eq("room-1"), gameRecordCaptor.capture());
    String firstEventId = gameRecordCaptor.getAllValues().get(0).getEnvelope().getEventId();
    String secondEventId = gameRecordCaptor.getAllValues().get(1).getEnvelope().getEventId();

    assertThat(secondEventId).isNotEqualTo(firstEventId);
  }

  @Test
  void testRecordsAreKeyedByAggregateIdSoTheSameRoomStaysOrdered() {

    producerService.sendGameRecord(ENDPOINT, "room-1");
    producerService.sendGameRecord(ENDPOINT, "room-1");
    producerService.sendGameRecord(ENDPOINT, "room-2");

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    verify(kafkaTemplate, times(3))
        .send(eq(TOPIC), keyCaptor.capture(), gameRecordCaptor.capture());

    // Same aggregate id -> same key -> same partition -> publish order preserved.
    assertThat(keyCaptor.getAllValues()).containsExactly("room-1", "room-1", "room-2");
  }
}
