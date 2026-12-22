package com.platform.hangman;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * The entry point of the hangman service: the standalone word game with its multiplayer rooms,
 * leaderboard and stats reporting.
 */
@SpringBootApplication
@EnableKafka
public class HangmanApplication {

  /**
   * Boots the hangman service.
   *
   * @param args the command-line arguments passed to the JVM
   */
  public static void main(String[] args) {

    SpringApplication.run(HangmanApplication.class, args);
  }
}
