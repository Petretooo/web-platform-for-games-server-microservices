package com.platform.chat.client;

import com.platform.chat.model.GameRoom;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the dots-and-boxes game service: room lookups for chat membership
 * checks (CHAT-02).
 */
@HttpExchange("/api/v1/dots-and-boxes/rooms")
@FunctionalInterface
public interface DotsAndBoxesGameServiceClient {

  /**
   * Loads one game room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetExchange("/{gameRoomId}")
  GameRoom findRoom(@PathVariable String gameRoomId);
}
