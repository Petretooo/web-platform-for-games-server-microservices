package com.platform.tictactoe.repository.gameroom;

import com.platform.tictactoe.model.TicTacToeGameRoom;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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
   * Finds one room by its id under a pessimistic write lock (GAME-11): the caller holds the row
   * until the transaction ends, so concurrent joins, moves and closes serialize on the room
   * instead of racing check-then-act. Only for write transactions.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, or null when no room matches
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT r FROM TicTacToeGameRoom r WHERE r.gameRoomId = :gameRoomId")
  TicTacToeGameRoom findByGameRoomIdForUpdate(String gameRoomId);

  /**
   * Finds one room by its id under a pessimistic write lock (GAME-11), for the leave/close paths
   * that address the room by its primary key.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, or null when no room matches
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT r FROM TicTacToeGameRoom r WHERE r.gameRoomId = :gameRoomId")
  TicTacToeGameRoom findByIdForUpdate(String gameRoomId);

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
