package aggregation;

import static org.assertj.core.api.Assertions.assertThat;

import aggregation.repository.StatsRepository;
import aggregation.service.consumer.StatsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Boots the production data-aggregation application on a random port with Eureka disabled and an
 * isolated Kafka Streams instance (its own application id and state dir) to prove the real
 * configuration — Kafka Streams topology, topic provisioning, MySQL datasource and Flyway
 * migrations — assembles cleanly.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "eureka.client.enabled=false",
      "spring.kafka.streams.application-id=data-aggregation-service-test",
      "spring.kafka.streams.state-dir=/tmp/kafka-streams-data-aggregation-test/"
    })
class DataAggregationApplicationTest {

  @Autowired private StatsService statsService;

  @Autowired private StatsRepository statsRepository;

  @Test
  void testApplicationContextAssemblesTheAggregationWiring() {

    assertThat(statsService).isNotNull();
    assertThat(statsRepository).isNotNull();
  }
}
