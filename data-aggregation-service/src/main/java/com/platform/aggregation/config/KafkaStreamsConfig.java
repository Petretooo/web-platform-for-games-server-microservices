package com.platform.aggregation.config;

import com.platform.aggregation.dto.GameRecord;
import com.platform.aggregation.model.Stats;
import com.platform.aggregation.service.consumer.StatsService;
import com.platform.common.event.EventEnvelope;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.KStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * The streaming topology: each game's record topic is mapped to a one-event stats row, the three
 * streams are merged, and every merged record is persisted while a SUCCESS/FAILURE status record
 * is reported to the aggregation topic.
 */
@Configuration
public class KafkaStreamsConfig {

  /**
   * The status reported when a counted event was persisted.
   */
  private static final String STATUS_SUCCESS = "SUCCESS";

  /**
   * The status reported when persisting a counted event failed.
   */
  private static final String STATUS_FAILURE = "FAILURE";

  /**
   * The record key every status record is sent under.
   */
  private static final String DATA_AGGREGATION_RECORD_KEY = "dataAggregationService";

  /**
   * Every game record counts as exactly one event.
   */
  private static final int SINGLE_EVENT_POPULARITY = 1;

  /**
   * Logger reporting persistence failures.
   */
  private static final Logger logger = LoggerFactory.getLogger(KafkaStreamsConfig.class);

  /**
   * Producer sending the status records.
   */
  private final KafkaTemplate<String, GameRecord> kafkaTemplate;

  /**
   * Service persisting the counted stats rows.
   */
  private final StatsService statsService;

  /**
   * Constructs the streaming configuration over the status producer and the stats service.
   *
   * @param kafkaTemplate the producer sending the SUCCESS/FAILURE status records
   * @param statsService the service persisting each counted game event
   */
  public KafkaStreamsConfig(
      KafkaTemplate<String, GameRecord> kafkaTemplate, StatsService statsService) {
    this.kafkaTemplate = kafkaTemplate;
    this.statsService = statsService;
  }

  /**
   * P0 fix (aggregation math): the old topology ran windowed aggregations with a CUMULATIVE
   * popularity counter and persisted EVERY intermediate snapshot as its own stats row, while the
   * stats API summed all rows at read time. That reported N(N+1)/2 "popularity" for N games and
   * grew the stats table quadratically. The aggregator also mutated the inbound value instead of
   * the aggregate.
   *
   * <p>Each game record is now counted exactly once (one row per event, counter = 1), so the API's
   * sum-over-rows equals the true popularity and rows grow linearly with events. The 3-minute
   * windows were dropped: no window dimension ever reached the Stats model or the REST API, so they
   * only produced duplicate data. (If windowed counts are ever wanted, use .suppress(...) so each
   * window emits its final value exactly once, and add a window column to the Stats model.)
   *
   * @param builder the streams builder Spring Kafka provides for the topology
   * @return the merged stats stream, peeked for persistence
   */
  @Bean
  public KStream<String, Stats> kStream(StreamsBuilder builder) {

    KStream<String, GameRecord> ticTacToeStream = builder.stream(KafkaTopics.TIC_TAC_TOE);
    KStream<String, GameRecord> dotsAndBoxesStream = builder.stream(KafkaTopics.DOTS_AND_BOXES);
    KStream<String, GameRecord> hangmanStream = builder.stream(KafkaTopics.HANGMAN);

    KStream<String, Stats> ticTacToeStats = ticTacToeStream.mapValues(this::mapToStats);
    KStream<String, Stats> dotsAndBoxesStats = dotsAndBoxesStream.mapValues(this::mapToStats);
    KStream<String, Stats> hangmanStats = hangmanStream.mapValues(this::mapToStats);

    KStream<String, Stats> combinedStreams =
        ticTacToeStats
            .merge(dotsAndBoxesStats)
            .merge(hangmanStats)
            .peek((key, value) -> persistAndReport(value));

    return combinedStreams;
  }

  /**
   * Maps a game record to the one-event stats row it counts as.
   *
   * @param gameRecord the record consumed from a game topic
   * @return the stats row counting the event exactly once
   */
  Stats mapToStats(GameRecord gameRecord) {

    Stats stats = new Stats();
    String gameTitle = gameRecord.getGameTitle().toString();
    stats.setGameTitle(gameTitle);
    String gameMode = gameRecord.getGameMode().toString();
    stats.setGameMode(gameMode);
    stats.setPopularityCounter(SINGLE_EVENT_POPULARITY);
    return stats;
  }

  /**
   * Persists the counted row and reports the outcome as a status record on the aggregation topic.
   *
   * @param stats the counted row to persist
   */
  void persistAndReport(Stats stats) {

    try {
      statsService.saveStats(stats);
      sendStatusRecord(STATUS_SUCCESS);
    } catch (RuntimeException exception) {
      // Both callees fail unchecked only (JPA DataAccessException, KafkaException);
      // report the failure status instead of losing the stream record.
      if (logger.isWarnEnabled()) {
        logger.warn("Error saving stats: {}", exception.getMessage(), exception);
      }
      sendStatusRecord(STATUS_FAILURE);
    }
  }

  private void sendStatusRecord(String status) {

    GameRecord statusRecord = new GameRecord();
    statusRecord.setStatus(status);
    // EVT-02: status records carry the versioned envelope too, keyed on the aggregation
    // service's own record key.
    statusRecord.setEnvelope(
        EventEnvelope.create(EventEnvelope.TYPE_AGGREGATION_STATUS, DATA_AGGREGATION_RECORD_KEY));
    kafkaTemplate.send(KafkaTopics.DATA_AGGREGATION, DATA_AGGREGATION_RECORD_KEY, statusRecord);
  }
}
