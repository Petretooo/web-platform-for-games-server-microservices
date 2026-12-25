package com.platform.hangman.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.platform.hangman.multiplayer.util.GameRoomStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One game try received from a room client over STOMP: who played, what was sent, when, and the
 * status of the room message.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class GameRoomTryDto {

  /**
   * The id of the user who played the try.
   */
  private String userId;

  /**
   * The name of the user who played the try.
   */
  private String senderName;

  /**
   * The try payload; null marks a lobby-only message.
   */
  private String message;

  /**
   * The date the try was sent.
   */
  private String date;

  /**
   * The status of the room message.
   */
  private GameRoomStatus status;

  /** GAME-14: client-generated idempotency key; a retry with the same id returns the stored result. */
  private String moveId;

  /** GAME-14: the room version the try was played against; a stale value is rejected with the current snapshot. */
  private Long expectedVersion;
}
