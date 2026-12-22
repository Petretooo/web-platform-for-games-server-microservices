package com.platform.hangman.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The lightweight lobby row of a hangman room: its display name and the id of its creator.
 */
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class GameRoomHangmanDto {

  /** The display name of the room. */
  @NotBlank
  @Size(max = 100)
  String gameRoomName;

  /** The id of the user who created the room. */
  @NotBlank String firstUserId;
}
