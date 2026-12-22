package com.platform.dotsandboxes.dto;

import com.platform.dotsandboxes.model.GameRoom;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The payload of a checked move: the room the move is played in and the move message itself.
 */
@Data
@NoArgsConstructor
public class DotsAndBoxesTryDto {

  /**
   * The room the move is played in.
   */
  @NotNull private GameRoom room;

  /**
   * The edge move message sent by the player.
   */
  @NotNull @Valid private DotsAndBoxesDto message;
}
