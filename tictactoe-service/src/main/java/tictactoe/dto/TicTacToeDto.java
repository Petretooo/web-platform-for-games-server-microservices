package tictactoe.dto;

import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tictactoe.utils.GameRoomStatus;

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
  private String senderId;

  /**
   * The square played, formatted as a single digit 0-8.
   */
  private String message;

  /**
   * The client-relayed board; never trusted, the server keeps the authoritative board.
   */
  private List<String> squares;

  /**
   * The room status the move was sent under.
   */
  private GameRoomStatus status;
}
