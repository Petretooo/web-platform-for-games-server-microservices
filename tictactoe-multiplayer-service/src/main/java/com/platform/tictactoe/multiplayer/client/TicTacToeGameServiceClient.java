package com.platform.tictactoe.multiplayer.client;

import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeTryDto;
import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Declarative HTTP client for the tictactoe game service: room lookups and game checks, the two
 * calls the multiplayer service makes.
 */
@HttpExchange("/api/v1/tictactoe/rooms")
public interface TicTacToeGameServiceClient {

  /**
   * Loads one game room by its id.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetExchange("/{gameRoomId}")
  TicTacToeGameRoom findRoom(@PathVariable String gameRoomId);

  /**
   * Checks one played try against the server-side truth.
   *
   * @param roomId the id of the room the try was played in
   * @param tryDto the room the try was played in and the try itself
   * @return the authoritative result of the checked try
   */
  @PostExchange("/{roomId}/validations")
  TicTacToeResultDto validateTry(@PathVariable String roomId, @RequestBody TicTacToeTryDto tryDto);
}
