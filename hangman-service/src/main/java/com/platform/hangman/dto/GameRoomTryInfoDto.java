package com.platform.hangman.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * The pairing of a room with the try that was made inside it, sent as one relay message.
 */
@Data
public class GameRoomTryInfoDto {

  /** The id of the room the try belongs to. */
  @NotBlank private String gameRoomId;

  /** The try that was made in the room. */
  @NotNull @Valid private GameRoomTryDto gameRoomTryDto;
}
