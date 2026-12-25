package com.platform.aggregation.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.platform.aggregation.dto.GameRecord;
import com.platform.aggregation.model.Stats;
import com.platform.aggregation.service.consumer.StatsService;
import com.platform.aggregation.util.GameMode;
import com.platform.aggregation.util.GameTitle;
import com.platform.common.event.EventEnvelope;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.KStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * Unit tests for {@link KafkaStreamsConfig}: the topology builds from the three game topics, every
 * record maps to a one-event stats row, and persisting reports SUCCESS or FAILURE on the
 * aggregation topic.
 */
@ExtendWith(MockitoExtension.class)
class KafkaStreamsConfigTest {

  private static final String STATUS_SUCCESS = "SUCCESS";

  private static final String STATUS_FAILURE = "FAILURE";

  private static final String RECORD_KEY = "dataAggregationService";

  private static final String EXPECTED_TITLE = "TICTACTOE";

  private static final String EXPECTED_MODE = "MULTIPLAYER";

  private static final String SAVE_FAILURE_MESSAGE = "save failed";

  private static final int SINGLE_EVENT_POPULARITY = 1;

  @Mock private KafkaTemplate<String, GameRecord> kafkaTemplate;

  @Mock private StatsService statsService;

  @InjectMocks private KafkaStreamsConfig kafkaStreamsConfig;

  @Test
  void testKStreamBuildsTheMergedTopology() {

    StreamsBuilder builder = new StreamsBuilder();

    KStream<String, Stats> topology = kafkaStreamsConfig.kStream(builder);

    assertThat(topology).isNotNull();
  }

  @Test
  void testMapToStatsCountsTheEventExactlyOnce() {

    GameRecord gameRecord = gameRecord(GameTitle.TICTACTOE, GameMode.MULTIPLAYER);

    Stats stats = kafkaStreamsConfig.mapToStats(gameRecord);

    String statsTitle = stats.getGameTitle();
    assertThat(statsTitle).isEqualTo(EXPECTED_TITLE);

    String statsMode = stats.getGameMode();
    assertThat(statsMode).isEqualTo(EXPECTED_MODE);

    long popularityCounter = stats.getPopularityCounter();
    assertThat(popularityCounter).isEqualTo(SINGLE_EVENT_POPULARITY);
  }

  @Test
  void testPersistAndReportSavesTheRowAndReportsSuccess() {

    Stats stats = new Stats();

    kafkaStreamsConfig.persistAndReport(stats);

    verify(statsService).saveStats(stats);

    ArgumentCaptor<GameRecord> statusRecordCaptor = ArgumentCaptor.forClass(GameRecord.class);
    verify(kafkaTemplate)
        .send(eq(KafkaTopics.DATA_AGGREGATION), eq(RECORD_KEY), statusRecordCaptor.capture());

    GameRecord statusRecord = statusRecordCaptor.getValue();
    String status = statusRecord.getStatus();
    assertThat(status).isEqualTo(STATUS_SUCCESS);
    // EVT-02: status records carry the versioned envelope too.
    assertThat(statusRecord.getEnvelope().getType())
        .isEqualTo(EventEnvelope.TYPE_AGGREGATION_STATUS);
    assertThat(statusRecord.getEnvelope().getSchemaVersion())
        .isEqualTo(EventEnvelope.CURRENT_SCHEMA_VERSION);
    assertThat(statusRecord.getEnvelope().getAggregateId()).isEqualTo(RECORD_KEY);
  }

  @Test
  void testPersistAndReportReportsFailureWhenSavingThrows() {

    Stats stats = new Stats();
    RuntimeException saveFailure = new RuntimeException(SAVE_FAILURE_MESSAGE);
    doThrow(saveFailure).when(statsService).saveStats(stats);

    kafkaStreamsConfig.persistAndReport(stats);

    ArgumentCaptor<GameRecord> statusRecordCaptor = ArgumentCaptor.forClass(GameRecord.class);
    verify(kafkaTemplate)
        .send(eq(KafkaTopics.DATA_AGGREGATION), eq(RECORD_KEY), statusRecordCaptor.capture());

    GameRecord statusRecord = statusRecordCaptor.getValue();
    String status = statusRecord.getStatus();
    assertThat(status).isEqualTo(STATUS_FAILURE);
  }

  private static GameRecord gameRecord(GameTitle gameTitle, GameMode gameMode) {

    GameRecord gameRecord = new GameRecord();
    gameRecord.setGameTitle(gameTitle);
    gameRecord.setGameMode(gameMode);
    return gameRecord;
  }
}
