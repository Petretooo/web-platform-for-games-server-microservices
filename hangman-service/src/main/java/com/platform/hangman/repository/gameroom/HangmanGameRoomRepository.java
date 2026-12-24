package com.platform.hangman.repository.gameroom;

import com.platform.hangman.model.HangmanGameRoom;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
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
