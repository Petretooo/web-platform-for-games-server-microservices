package com.platform.hangman.multiplayer.client;

import com.platform.hangman.multiplayer.dto.GameRoomDto;
import com.platform.hangman.multiplayer.dto.GameRoomInfoDto;
import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Declarative HTTP client for the hangman game service: room lookups and game checks, the two
 * calls the multiplayer service makes.
 */
@HttpExchange("/api/v1/hangman/rooms")
public interface HangmanGameServiceClient {

  /**
   * Loads one game room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetExchange("/{gameRoomId}")
  GameRoomInfoDto findRoom(@PathVariable String gameRoomId);

  /**
   * Checks one played try against the server-side truth.
   *
   * @param roomId the id of the room the try was played in
   * @param gameRoomDto the room the try was played in and the try itself
   * @return the authoritative result of the checked try
   */
  @PostExchange("/{roomId}/validations")
  GameRoomResultsDto validateTry(@PathVariable String roomId, @RequestBody GameRoomDto gameRoomDto);
}
