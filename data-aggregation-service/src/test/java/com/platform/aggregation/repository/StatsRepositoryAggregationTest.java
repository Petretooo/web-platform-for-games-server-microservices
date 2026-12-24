package com.platform.aggregation.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.model.Stats;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * Repository tests for the DB-04 SQL {@code GROUP BY} aggregates: the summed popularity per title
 * and mode must match the historical in-memory grouping, be ordered deterministically, and not
 * overflow an {@code int} at large volumes. Runs the real JPA/Hibernate stack against H2; Kafka
 * Streams is configured but never started.
 */
@SpringBootTest(
    properties = {
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.jpa.generate-ddl=true",
      // application.yml forces MySQLDialect (engine=InnoDB DDL); H2 needs its own.
      "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
      "spring.kafka.admin.auto-registration-enabled=false",
      "spring.flyway.enabled=false",
      "spring.datasource.url=jdbc:h2:mem:aggregation-db04;DB_CLOSE_DELAY=-1",
      "spring.datasource.driver-class-name=org.h2.Driver",
      "spring.datasource.username=sa",
      "spring.datasource.password=",
      "eureka.client.enabled=false",
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "spring.kafka.streams.application-id=data-aggregation-service-db04-test",
      "spring.kafka.streams.state-dir=/tmp/kafka-streams-data-aggregation-db04-test/",
      "spring.kafka.streams.auto-startup=false"
    })
@TestPropertySource(properties = "spring.jpa.defer-datasource-initialization=true")
class StatsRepositoryAggregationTest {

  @Autowired private StatsRepository statsRepository;

  @BeforeEach
  void clearStats() {

    statsRepository.deleteAll();
  }

  @Test
  void findAggregatedStatsSumsPopularityPerTitleAndMode() {

    save("TICTACTOE", "MULTIPLAYER", 2L);
    save("TICTACTOE", "MULTIPLAYER", 3L);
    save("TICTACTOE", "SINGLEPLAYER", 4L);
    save("HANGMAN", "MULTIPLAYER", 5L);

    List<StatsDto> aggregated = statsRepository.findAggregatedStats();

    assertThat(aggregated)
        .containsExactly(
            new StatsDto("HANGMAN", "MULTIPLAYER", 5L),
            new StatsDto("TICTACTOE", "MULTIPLAYER", 5L),
            new StatsDto("TICTACTOE", "SINGLEPLAYER", 4L));
  }

  @Test
  void findAggregatedStatsByGameTitleFiltersToOneTitle() {

    save("TICTACTOE", "MULTIPLAYER", 2L);
    save("TICTACTOE", "SINGLEPLAYER", 7L);
    save("HANGMAN", "MULTIPLAYER", 5L);

    List<StatsDto> aggregated = statsRepository.findAggregatedStatsByGameTitle("TICTACTOE");

    assertThat(aggregated)
        .containsExactly(
            new StatsDto("TICTACTOE", "MULTIPLAYER", 2L),
            new StatsDto("TICTACTOE", "SINGLEPLAYER", 7L));
  }

  @Test
  void findAggregatedStatsOnAnEmptyTableReturnsNothing() {

    assertThat(statsRepository.findAggregatedStats()).isEmpty();
    assertThat(statsRepository.findAggregatedStatsByGameTitle("TICTACTOE")).isEmpty();
  }

  @Test
  void findAggregatedStatsDoesNotOverflowTheIntRange() {

    // Two rows whose sum exceeds Integer.MAX_VALUE: the SQL SUM must stay a long.
    save("TICTACTOE", "MULTIPLAYER", (long) Integer.MAX_VALUE);
    save("TICTACTOE", "MULTIPLAYER", 1L);

    List<StatsDto> aggregated = statsRepository.findAggregatedStats();

    assertThat(aggregated)
        .containsExactly(new StatsDto("TICTACTOE", "MULTIPLAYER", (long) Integer.MAX_VALUE + 1L));
  }

  private void save(String gameTitle, String gameMode, long popularityCounter) {

    Stats stats = new Stats();
    stats.setGameTitle(gameTitle);
    stats.setGameMode(gameMode);
    stats.setPopularityCounter(popularityCounter);
    statsRepository.saveAndFlush(stats);
  }
}
