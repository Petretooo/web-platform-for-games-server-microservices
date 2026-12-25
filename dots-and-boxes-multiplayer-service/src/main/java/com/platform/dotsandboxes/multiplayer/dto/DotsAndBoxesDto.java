package com.platform.dotsandboxes.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.platform.dotsandboxes.multiplayer.util.GameRoomStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The game message a room client sends: the sender and the try payload, plus the lifecycle status
 * travelling with it.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DotsAndBoxesDto {

  /**
   * The id of the user who sent the message.
   */
  private String senderId;

  /**
   * The payload of the message; null on lobby-only messages.
   */
  private String message;

  /**
   * The lifecycle status accompanying the message.
   */
  private GameRoomStatus status;

  /** GAME-14: client-generated idempotency key; a retry with the same id returns the stored result. */
  private String moveId;

  /** GAME-14: the game version the move was played against; a stale value is rejected with the current version. */
  private Long expectedVersion;
}
