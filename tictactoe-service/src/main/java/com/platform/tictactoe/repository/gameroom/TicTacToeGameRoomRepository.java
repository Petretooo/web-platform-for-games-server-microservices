package com.platform.tictactoe.repository.gameroom;

import com.platform.tictactoe.model.TicTacToeGameRoom;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * The Spring Data repository persisting the tic-tac-toe game rooms.
 */
@Repository
public interface TicTacToeGameRoomRepository extends JpaRepository<TicTacToeGameRoom, String> {

  /**
   * Finds one room by its id.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, or null when no room matches
   */
  TicTacToeGameRoom findByGameRoomId(String gameRoomId);

  /**
   * Finds every room still open for play.
   *
   * @return the list of active rooms
   */
  List<TicTacToeGameRoom> findByActiveTrue();
}
