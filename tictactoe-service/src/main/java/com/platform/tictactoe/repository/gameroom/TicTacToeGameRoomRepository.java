package com.platform.tictactoe.repository.gameroom;

import com.platform.tictactoe.model.TicTacToeGameRoom;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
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

  /**
   * Finds every room still open for play with its game and the game's join rows fetched in the
   * same query (DB-05): the EAGER {@code game} and {@code game.users} associations otherwise
   * cost one extra query per room per association when listing.
   *
   * @return the active rooms, game and join rows initialized
   */
  @Query(
      "SELECT DISTINCT r FROM TicTacToeGameRoom r "
          + "LEFT JOIN FETCH r.game g LEFT JOIN FETCH g.users WHERE r.active = true")
  List<TicTacToeGameRoom> findActiveWithGameAndUsers();
}
