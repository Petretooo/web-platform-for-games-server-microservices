package com.platform.hangman.repository.gameroom;

import com.platform.hangman.model.HangmanGameRoom;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/**
 * The Spring Data repository over the multiplayer hangman rooms.
 */
public interface HangmanGameRoomRepository extends JpaRepository<HangmanGameRoom, String> {

  /**
   * Finds one room by its database id.
   *
   * @param gameRoomId the database id of the room
   * @return the room, or {@code null} when no room has the id
   */
  HangmanGameRoom findByGameRoomId(String gameRoomId);

  /**
   * Finds one room by its id under a pessimistic write lock (GAME-11): the caller holds the row
   * until the transaction ends, so concurrent joins, tries and finalizations serialize on the
   * room instead of racing check-then-act. Only for write transactions.
   *
   * @param gameRoomId the id of the room to find
   * @return the room, or {@code null} when no room has the id
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT r FROM HangmanGameRoom r WHERE r.gameRoomId = :gameRoomId")
  HangmanGameRoom findByGameRoomIdForUpdate(String gameRoomId);

  /**
   * Lists every room that is still active.
   *
   * @return the active rooms
   */
  List<HangmanGameRoom> findByActiveTrue();

  /**
   * Lists every active room with both player games fetched in the same query (DB-05): the
   * EAGER {@code firstUserGame}/{@code secondUserGame} associations otherwise cost one extra
   * query per room per association when listing.
   *
   * @return the active rooms, player games initialized
   */
  @Query(
      "SELECT DISTINCT r FROM HangmanGameRoom r "
          + "LEFT JOIN FETCH r.firstUserGame LEFT JOIN FETCH r.secondUserGame "
          + "WHERE r.active = true")
  List<HangmanGameRoom> findActiveWithGames();
}
