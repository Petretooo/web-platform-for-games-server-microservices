package com.platform.tictactoe.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.platform.common.event.EventEnvelope;
import com.platform.tictactoe.dto.GameRecord;
import com.platform.tictactoe.util.GameMode;
import com.platform.tictactoe.util.GameTitle;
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

  private static final String ENDPOINT = "/api/v1/tictactoe/rooms/create";

  private static final String SUCCESS_STATUS = "SUCCESS";

  @Mock private KafkaTemplate<String, GameRecord> kafkaTemplate;

  @InjectMocks private GameRecordProducerService producerService;

  @Captor private ArgumentCaptor<GameRecord> recordCaptor;

  @Test
  void testSendGameRecordPublishesTheRecordUnderTheWireContract() {

    producerService.sendGameRecord(ENDPOINT);

    verify(kafkaTemplate)
        .send(
            eq(GameRecordProducerService.GAME_STATS_DATA_TOPIC),
            eq(GameRecordProducerService.TIC_TAC_TOE_RECORD_KEY),
            recordCaptor.capture());

    GameRecord record = recordCaptor.getValue();
    assertThat(record.getGameTitle()).isEqualTo(GameTitle.TICTACTOE);
    assertThat(record.getGameMode()).isEqualTo(GameMode.MULTIPLAYER);
    assertThat(record.getUserId()).isNull();
    assertThat(record.getEndpoint()).isEqualTo(ENDPOINT);
    assertThat(record.getStatus()).isEqualTo(SUCCESS_STATUS);
  }

  @Test
  void testSendGameRecordStampsAVersionedEnvelopeWithTheAggregateId() {

    producerService.sendGameRecord(ENDPOINT, "room-1");

    verify(kafkaTemplate)
        .send(
            eq(GameRecordProducerService.GAME_STATS_DATA_TOPIC),
            eq("room-1"),
            recordCaptor.capture());

    EventEnvelope envelope = recordCaptor.getValue().getEnvelope();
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

    verify(kafkaTemplate, times(2))
        .send(
            eq(GameRecordProducerService.GAME_STATS_DATA_TOPIC),
            eq("room-1"),
            recordCaptor.capture());
    String firstEventId = recordCaptor.getAllValues().get(0).getEnvelope().getEventId();
    String secondEventId = recordCaptor.getAllValues().get(1).getEnvelope().getEventId();

    assertThat(secondEventId).isNotEqualTo(firstEventId);
  }

  @Test
  void testRecordsAreKeyedByAggregateIdSoTheSameRoomStaysOrdered() {

    producerService.sendGameRecord(ENDPOINT, "room-1");
    producerService.sendGameRecord(ENDPOINT, "room-1");
    producerService.sendGameRecord(ENDPOINT, "room-2");

    ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
    verify(kafkaTemplate, times(3))
        .send(
            eq(GameRecordProducerService.GAME_STATS_DATA_TOPIC),
            keyCaptor.capture(),
            recordCaptor.capture());

    // Same aggregate id -> same key -> same partition -> publish order preserved.
    assertThat(keyCaptor.getAllValues()).containsExactly("room-1", "room-1", "room-2");
  }
}
