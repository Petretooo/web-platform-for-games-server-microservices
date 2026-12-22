package com.platform.dotsandboxes;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * The entry point of the dots-and-boxes service: exposes the dots-and-boxes REST surface and wires
 * the Kafka record producer and the aggregation status listener.
 */
@SpringBootApplication
@EnableKafka
public class DotsAndBoxesApplication {

  /**
   * Boots the dots-and-boxes service.
   *
   * @param args the command-line arguments passed to the JVM
   */
  public static void main(String[] args) {

    SpringApplication.run(DotsAndBoxesApplication.class, args);
  }
}
