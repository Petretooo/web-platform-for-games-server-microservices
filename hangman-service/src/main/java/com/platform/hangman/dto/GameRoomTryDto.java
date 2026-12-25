package com.platform.hangman.dto;

import com.platform.hangman.util.GameRoomStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * A single message a player sends to a game room over the relay channel: who sent it, what they
 * sent (a letter try), when, and what kind of message it is.
 */
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@ToString
public class GameRoomTryDto {

  /** The id of the user who sent the message. */
  @NotBlank private String userId;

  /** The display name of the sender. */
  private String senderName;

  /** The message content: the letter tried for a try message. */
  @NotBlank
  @Size(max = 1)
  private String message;

  /** The date the message was sent. */
  private String date;

  /** The kind of message (join, try or leave). */
  @NotNull private GameRoomStatus status;

  /** GAME-14: client-generated idempotency key; a retry with the same id returns the stored result. */
  private String moveId;

  /** GAME-14: the room version the try was played against; a stale value is rejected with the current snapshot. */
  private Long expectedVersion;
}
