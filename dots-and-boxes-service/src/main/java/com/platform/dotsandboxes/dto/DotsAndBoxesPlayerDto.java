package com.platform.dotsandboxes.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

/**
 * The payload joining or leaving a room: which room and which player.
 */
@Setter
@Getter
public class DotsAndBoxesPlayerDto {

  /**
   * The id of the room the player acts in.
   */
  @NotBlank String gameRoomId;

  /**
   * The id of the player joining or leaving the room.
   */
  @NotBlank String userId;
}
