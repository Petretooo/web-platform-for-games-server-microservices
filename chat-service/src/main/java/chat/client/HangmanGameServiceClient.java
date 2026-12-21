package chat.client;

import chat.dto.GameRoomInfoDto;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative HTTP client for the hangman game service: room lookups for chat membership checks
 * (CHAT-02). Wire contract: the path must not change.
 */
@HttpExchange("/api/v1/multiplayer/hangman")
public interface HangmanGameServiceClient {

  /**
   * Loads one game room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetExchange("/{gameRoomId}")
  GameRoomInfoDto findRoom(@PathVariable String gameRoomId);
}
