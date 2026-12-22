package com.platform.tictactoe.multiplayer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the tictactoe multiplayer service: brokers STOMP game traffic over WebSocket and
 * delegates room state and game checks to the tictactoe game service over REST.
 */
@SpringBootApplication
public class TicTacToeMultiplayerApplication {

  /**
   * Boots the tictactoe multiplayer service.
   *
   * @param args command-line arguments handed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(TicTacToeMultiplayerApplication.class, args);
  }
}
