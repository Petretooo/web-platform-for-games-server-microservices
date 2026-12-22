package com.platform.chat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the chat service: the STOMP-over-WebSocket chat backend for game rooms, with
 * every room history persisted in MongoDB.
 */
@SpringBootApplication
public class ChatApplication {

  /**
   * Boots the chat service.
   *
   * @param args command-line arguments handed to Spring Boot
   */
  public static void main(String[] args) {
    SpringApplication.run(ChatApplication.class, args);
  }
}
