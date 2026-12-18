package tictactoe.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import tictactoe.model.TicTacToeGameRoom;

/**
 * The payload checking one played move: the room the move was played in and the move itself.
 */
@Data
@NoArgsConstructor
public class TicTacToeTryDto {

  /**
   * The room the move was played in; only its id is trusted.
   */
  private TicTacToeGameRoom room;

  /**
   * The move message relayed by the room client.
   */
  private TicTacToeDto message;
}
