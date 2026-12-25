package com.platform.aggregation;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.aggregation.dto.GameRecord;
import com.platform.aggregation.repository.StatsRepository;
import com.platform.aggregation.util.GameMode;
import com.platform.aggregation.util.GameRecordSerializer;
import com.platform.aggregation.util.GameTitle;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Collections;
import java.util.Properties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end integration test of the aggregation pipeline against real Kafka and MySQL
 * containers (QA-03): a game record produced to a per-game topic is consumed by the Kafka
 * Streams topology, persisted as a stats row by Flyway-managed MySQL, and reported as a
 * SUCCESS status record whose consumer offset commits. Skipped automatically when Docker is
 * unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.jpa.generate-ddl=false",
      "spring.jpa.hibernate.ddl-auto=validate"
    })
class DataAggregationIntegrationTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("aggregation_it")
          .withUsername("root")
          .withPassword("root");

  private static final KafkaContainer KAFKA = new KafkaContainer();

  static {
    // Start eagerly: DynamicPropertySource is resolved while the Spring
    // context bootstraps, before @Testcontainers' @BeforeAll would run.
    MYSQL.start();
    KAFKA.start();
  }

  @DynamicPropertySource
  static void containerProperties(DynamicPropertyRegistry registry) throws Exception {
    registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
    registry.add("spring.datasource.username", MYSQL::getUsername);
    registry.add("spring.datasource.password", MYSQL::getPassword);
    registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    registry.add(
        "spring.kafka.streams.properties.state.dir",
        () -> {
          try {
            return Files.createTempDirectory("aggregation-streams-").toFile().getAbsolutePath();
          } catch (java.io.IOException exception) {
            throw new IllegalStateException("could not allocate a streams state dir", exception);
          }
        });
  }

  @Autowired private StatsRepository statsRepository;

  @Test
  void gameRecordIsPersistedByTheStreamsTopology() throws Exception {
    GameRecord record = new GameRecord();
    record.setGameTitle(GameTitle.TICTACTOE);
    record.setGameMode(GameMode.MULTIPLAYER);

    try (KafkaProducer<String, GameRecord> producer = producer()) {
      producer.send(new ProducerRecord<>("ticTacToeStatsDataTopic", "key-1", record)).get();
    }

    awaitStatsRow("TICTACTOE");

    assertThat(statsRepository.findAllByGameTitle("TICTACTOE"))
        .hasSize(1)
        .first()
        .satisfies(stats -> {
          assertThat(stats.getGameMode()).isEqualTo("MULTIPLAYER");
          assertThat(stats.getPopularityCounter()).isEqualTo(1);
        });
  }

  @Test
  void statusRecordIsConsumedAndItsOffsetCommits() throws Exception {
    GameRecord record = new GameRecord();
    record.setGameTitle(GameTitle.HANGMAN);
    record.setGameMode(GameMode.SINGLEPLAYER);

    try (KafkaProducer<String, GameRecord> producer = producer()) {
      producer.send(new ProducerRecord<>("hangmanStatsDataTopic", "key-2", record)).get();
    }

    Properties consumerProperties = new Properties();
    consumerProperties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
    consumerProperties.put(ConsumerConfig.GROUP_ID_CONFIG, "aggregation-it-status");
    consumerProperties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    consumerProperties.put(
        ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    consumerProperties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    consumerProperties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");

    try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProperties)) {
      consumer.subscribe(Collections.singletonList("dataAggregationDataTopic"));
      ConsumerRecord<String, String> statusRecord = null;
      long deadline = System.currentTimeMillis() + 60_000L;
      com.fasterxml.jackson.databind.ObjectMapper mapper =
          new com.fasterxml.jackson.databind.ObjectMapper();
      while (System.currentTimeMillis() < deadline && statusRecord == null) {
        for (ConsumerRecord<String, String> candidate : consumer.poll(Duration.ofSeconds(5))) {
          if ("SUCCESS".equals(mapper.readTree(candidate.value()).get("status").asText())) {
            statusRecord = candidate;
            break;
          }
        }
      }
      assertThat(statusRecord).as("a SUCCESS status record").isNotNull();
      org.apache.kafka.common.TopicPartition partition =
          new org.apache.kafka.common.TopicPartition(
              statusRecord.topic(), statusRecord.partition());
      consumer.commitSync(
          Collections.singletonMap(
              partition,
              new org.apache.kafka.clients.consumer.OffsetAndMetadata(statusRecord.offset() + 1)));

      assertThat(consumer.committed(Collections.singleton(partition)).get(partition).offset())
          .isEqualTo(statusRecord.offset() + 1);
    }
  }

  @Test
  void sameRoomRecordsAreConsumedInProduceOrderFromOnePartition() throws Exception {
    // EVT-03: records keyed by the same aggregate id hash to the same partition, so a
    // consumer sees them in publish order.
    GameRecord first = new GameRecord();
    first.setGameTitle(GameTitle.TICTACTOE);
    first.setGameMode(GameMode.MULTIPLAYER);
    first.setEndpoint("/api/v1/tictactoe/rooms/create");
    GameRecord second = new GameRecord();
    second.setGameTitle(GameTitle.TICTACTOE);
    second.setGameMode(GameMode.MULTIPLAYER);
    second.setEndpoint("/api/v1/tictactoe/rooms/join");

    try (KafkaProducer<String, GameRecord> producer = producer()) {
      producer.send(new ProducerRecord<>("ticTacToeStatsDataTopic", "room-order-1", first)).get();
      producer.send(new ProducerRecord<>("ticTacToeStatsDataTopic", "room-order-1", second)).get();
    }

    Properties consumerProperties = new Properties();
    consumerProperties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
    consumerProperties.put(ConsumerConfig.GROUP_ID_CONFIG, "aggregation-it-ordering");
    consumerProperties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    consumerProperties.put(
        ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
    consumerProperties.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
    consumerProperties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");

    java.util.List<ConsumerRecord<String, String>> ordered = new java.util.ArrayList<>();
    long deadline = System.currentTimeMillis() + 60_000L;
    com.fasterxml.jackson.databind.ObjectMapper mapper =
        new com.fasterxml.jackson.databind.ObjectMapper();
    try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProperties)) {
      consumer.subscribe(Collections.singletonList("ticTacToeStatsDataTopic"));
      while (System.currentTimeMillis() < deadline && ordered.size() < 2) {
        for (ConsumerRecord<String, String> candidate : consumer.poll(Duration.ofSeconds(5))) {
          if ("room-order-1".equals(candidate.key())) {
            ordered.add(candidate);
          }
        }
      }
    }

    assertThat(ordered).hasSize(2);
    assertThat(ordered.get(0).partition()).isEqualTo(ordered.get(1).partition());
    assertThat(ordered.get(1).offset()).isGreaterThan(ordered.get(0).offset());
    assertThat(mapper.readTree(ordered.get(0).value()).get("endpoint").asText())
        .isEqualTo("/api/v1/tictactoe/rooms/create");
    assertThat(mapper.readTree(ordered.get(1).value()).get("endpoint").asText())
        .isEqualTo("/api/v1/tictactoe/rooms/join");
  }

  private KafkaProducer<String, GameRecord> producer() {
    Properties properties = new Properties();
    properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
    properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
    properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, GameRecordSerializer.class);
    return new KafkaProducer<>(properties);
  }

  private void awaitStatsRow(String gameTitle) {
    long deadline = System.currentTimeMillis() + 60_000L;
    while (System.currentTimeMillis() < deadline) {
      if (!statsRepository.findAllByGameTitle(gameTitle).isEmpty()) {
        return;
      }
      try {
        Thread.sleep(500);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        throw new AssertionError("interrupted while waiting for the stats row", interrupted);
      }
    }
    throw new AssertionError("no stats row for " + gameTitle + " within 60 seconds");
  }
}
