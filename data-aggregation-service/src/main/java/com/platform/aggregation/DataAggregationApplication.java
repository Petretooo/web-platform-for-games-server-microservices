package com.platform.aggregation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafkaStreams;

/**
 * Entry point of the data-aggregation service: consumes the per-game record topics with Kafka
 * Streams, counts every game event into a stats row and serves the aggregated popularity over
 * REST.
 */
@SpringBootApplication
@EnableKafkaStreams
public class DataAggregationApplication {

  /**
   * Boots the data-aggregation service.
   *
   * @param args command-line arguments handed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(DataAggregationApplication.class, args);
  }
}
