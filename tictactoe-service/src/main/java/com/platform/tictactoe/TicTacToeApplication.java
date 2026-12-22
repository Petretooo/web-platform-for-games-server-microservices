package com.platform.tictactoe;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * The entry point of the tic-tac-toe service: exposes the tic-tac-toe REST surface and wires the
 * Kafka record producer and the aggregation status listener.
 */
@SpringBootApplication
@EnableKafka
public class TicTacToeApplication {

  /**
   * Boots the tic-tac-toe service.
   *
   * @param args the command-line arguments passed to the JVM
   */
  public static void main(String[] args) {

    SpringApplication.run(TicTacToeApplication.class, args);
  }
}
