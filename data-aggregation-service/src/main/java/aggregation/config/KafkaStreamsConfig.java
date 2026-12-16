package aggregation.config;

import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.KStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import org.springframework.kafka.core.KafkaTemplate;

import aggregation.dto.GameRecord;
import aggregation.model.Stats;
import aggregation.service.consumer.StatsService;

@Configuration
@EnableKafkaStreams
public class KafkaStreamsConfig {
	
	private static final String DATA_AGGREGATION_SERVICE = "dataAggregationDataTopic";
	private static final String DATA_AGGREGATION_SERVICE_KEY = "dataAggregationService";
	
	private static final String STATUS_SUCCESS = "SUCCESS";
	private static final String STATUS_FAILURE = "FAILURE";
	
	@Autowired
	private KafkaTemplate<String, GameRecord> kafkaTemplate;

	@Autowired
	private StatsService statsService;

	/**
	 * P0 fix (aggregation math): the old topology ran windowed aggregations with a
	 * CUMULATIVE popularity counter and persisted EVERY intermediate snapshot as its
	 * own stats row, while the stats API summed all rows at read time. That reported
	 * N(N+1)/2 "popularity" for N games and grew the stats table quadratically.
	 * The aggregator also mutated the inbound value instead of the aggregate.
	 *
	 * Each game record is now counted exactly once (one row per event, counter = 1),
	 * so the API's sum-over-rows equals the true popularity and rows grow linearly
	 * with events. The 3-minute windows were dropped: no window dimension ever
	 * reached the Stats model or the REST API, so they only produced duplicate data.
	 * (If windowed counts are ever wanted, use .suppress(...) so each window emits
	 * its final value exactly once, and add a window column to the Stats model.)
	 */
	@Bean
	public KStream<String, Stats> kStream(StreamsBuilder builder) {

		KStream<String, GameRecord> ticTactoeStream = builder.stream("ticTacToeStatsDataTopic");
		
		KStream<String, GameRecord> dotsAndBoxesStream = builder.stream("dotsAndBoxesStatsDataTopic");

		KStream<String, GameRecord> hangmanStream = builder.stream("hangmanStatsDataTopic");

		KStream<String, Stats> ticTacToeStats = ticTactoeStream
				.mapValues(gameRecord -> mapToStats(gameRecord));

		KStream<String, Stats> dotsAndBoxesStats = dotsAndBoxesStream
				.mapValues(gameRecord -> mapToStats(gameRecord));

		KStream<String, Stats> hangmanStats = hangmanStream
				.mapValues(gameRecord -> mapToStats(gameRecord));

		KStream<String, Stats> combinedStreams = ticTacToeStats
				.merge(dotsAndBoxesStats)
				.merge(hangmanStats)
				.peek((key, value) -> {
            try {
                statsService.saveStats(value);
                GameRecord gameRecord = new GameRecord();
                gameRecord.setStatus(STATUS_SUCCESS);
                sendGameRecord(gameRecord);
            } catch (Exception e) {
                System.err.println("Error saving stats: " + e.getMessage());
                GameRecord gameRecord = new GameRecord();
                gameRecord.setStatus(STATUS_FAILURE);
                sendGameRecord(gameRecord);
            }
        });
				
		return combinedStreams;
	}

	private Stats mapToStats(GameRecord gameRecord) {

		Stats stats = new Stats();
		stats.setGameTitle(gameRecord.getGameTitle().toString());
		stats.setGameMode(gameRecord.getGameMode().toString());
		stats.setPopularityCounter(1);
		return stats;
	}

	public void sendGameRecord(GameRecord status) {
		kafkaTemplate.send(DATA_AGGREGATION_SERVICE, DATA_AGGREGATION_SERVICE_KEY, status);
	}
}