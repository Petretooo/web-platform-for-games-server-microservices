package com.platform.dotsandboxes.multiplayer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the dots-and-boxes multiplayer service: brokers STOMP game traffic over WebSocket
 * and delegates room state and game checks to the dots-and-boxes game service over REST.
 */
@SpringBootApplication
public class DotsAndBoxesMultiplayerApplication {

  /**
   * Boots the dots-and-boxes multiplayer service.
   *
   * @param args command-line arguments handed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(DotsAndBoxesMultiplayerApplication.class, args);
  }
}
