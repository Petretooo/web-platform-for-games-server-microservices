package com.platform.dotsandboxes.multiplayer.client;

import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesTryDto;
import com.platform.dotsandboxes.multiplayer.dto.PlayerCommand;
import com.platform.dotsandboxes.multiplayer.model.GameRoom;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Declarative HTTP client for the dots-and-boxes game service: room lookups and game checks, the
 * two calls the multiplayer service makes.
 */
@HttpExchange("/api/v1/dots-and-boxes/rooms")
public interface DotsAndBoxesGameServiceClient {

  /**
   * Loads one game room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetExchange("/{gameRoomId}")
  GameRoom findRoom(@PathVariable String gameRoomId);

  /**
   * Checks one played try against the server-side truth.
   *
   * @param roomId the id of the room the try was played in
   * @param tryDto the room the try was played in and the try itself
   * @return the authoritative result of the checked try
   */
  @PostExchange("/{roomId}/validations")
  DotsAndBoxesResultDto validateTry(
      @PathVariable String roomId, @RequestBody DotsAndBoxesTryDto tryDto);

  /**
   * Seats a player in a room (GAME-13): the game service persists the slot and the room state.
   *
   * @param roomId the id of the room to join
   * @param command the player joining
   * @return the room after the join
   */
  @PostExchange("/{roomId}/players")
  GameRoom joinRoom(@PathVariable String roomId, @RequestBody PlayerCommand command);

  /**
   * Marks a seated player ready (GAME-13): readiness is persisted server-side.
   *
   * @param roomId the id of the room
   * @param command the player marking themselves ready
   */
  @PostExchange("/{roomId}/ready")
  void markReady(@PathVariable String roomId, @RequestBody PlayerCommand command);
}
