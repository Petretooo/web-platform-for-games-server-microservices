package com.platform.dotsandboxes.dto;

import com.platform.dotsandboxes.util.GameRoomStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The message a player sends through the room: the edge move to apply and the status of the
 * message.
 */
@Setter
@Getter
@NoArgsConstructor
public class DotsAndBoxesDto {

  /**
   * The id of the player sending the message.
   */
  @NotBlank private String senderId;

  /**
   * The edge move in the "A1-B2" format: the from-dot, the separator and the to-dot.
   */
  @NotBlank private String message;

  /**
   * The status carried by the room message.
   */
  @NotNull private GameRoomStatus status;

  /** GAME-14: client-generated idempotency key; a retry with the same id returns the stored result. */
  private String moveId;

  /** GAME-14: the game version the move was played against; a stale value is rejected with the current version. */
  private Long expectedVersion;
}
