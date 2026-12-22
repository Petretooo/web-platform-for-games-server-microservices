package com.platform.hangman.multiplayer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the hangman multiplayer service: brokers STOMP game traffic over WebSocket and
 * delegates room state and game checks to the hangman game service over REST.
 */
@SpringBootApplication
public class HangmanMultiplayerApplication {

  /**
   * Boots the hangman multiplayer service.
   *
   * @param args command-line arguments handed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(HangmanMultiplayerApplication.class, args);
  }
}
