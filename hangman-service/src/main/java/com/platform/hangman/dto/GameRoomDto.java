package com.platform.hangman.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * The payload of the check-game and make-try relay messages: the room state and the try that was
 * made, travelling together over the relay channel.
 */
@Data
public class GameRoomDto {

  /** The current state of the room. */
  @NotNull @Valid private GameRoomInfoDto gameRoomInfoDto;

  /** The try that was made in the room. */
  @NotNull @Valid private GameRoomTryDto gameRoomTryDto;
}
