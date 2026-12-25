package com.platform.tictactoe.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.platform.tictactoe.multiplayer.util.GameRoomStatus;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The game message a room client sends: the sender, the try payload and the squares played, plus
 * the lifecycle status travelling with it.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TicTacToeDto {

  /**
   * The id of the user who sent the message.
   */
  private String senderId;

  /**
   * The payload of the message; null on lobby-only messages.
   */
  private String message;

  /**
   * The squares played in the try, as square identifiers.
   */
  private List<String> squares;

  /**
   * The lifecycle status accompanying the message.
   */
  private GameRoomStatus status;

  /** GAME-14: client-generated idempotency key; a retry with the same id returns the stored result. */
  private String moveId;

  /** GAME-14: the game version the move was played against; a stale value is rejected with the current version. */
  private Long expectedVersion;
}
