package tictactoe.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
  @NotNull private TicTacToeGameRoom room;

  /**
   * The move message relayed by the room client.
   */
  @NotNull @Valid private TicTacToeDto message;
}
