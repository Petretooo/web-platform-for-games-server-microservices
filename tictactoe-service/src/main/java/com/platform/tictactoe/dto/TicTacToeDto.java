package com.platform.tictactoe.dto;

import com.platform.tictactoe.util.GameRoomStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One move message relayed by a room client: the sender, the square played and the room state
 * around the move.
 */
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeDto {

  /**
   * The user that played the move.
   */
  @NotBlank private String senderId;

  /**
   * The square played, formatted as a single digit 0-8.
   */
  @NotBlank private String message;

  /**
   * The client-relayed board; never trusted, the server keeps the authoritative board.
   */
  @NotNull
  @Size(max = 9)
  private List<String> squares;

  /**
   * The room status the move was sent under.
   */
  @NotNull private GameRoomStatus status;

  /** GAME-14: client-generated idempotency key; a retry with the same id returns the stored result. */
  private String moveId;

  /** GAME-14: the game version the move was played against; a stale value is rejected with the current version. */
  private Long expectedVersion;
}
