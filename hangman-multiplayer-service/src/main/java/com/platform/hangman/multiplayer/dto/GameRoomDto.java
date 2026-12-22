package com.platform.hangman.multiplayer.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The payload posted to the hangman game service's game-check endpoint: the room's current state
 * and the try to check.
 */
@Setter
@Getter
@NoArgsConstructor
public class GameRoomDto {

  /**
   * The room's current state, loaded from the hangman game service.
   */
  private GameRoomInfoDto gameRoomInfoDto;

  /**
   * The try received from a client.
   */
  private GameRoomTryDto gameRoomTryDto;
}
