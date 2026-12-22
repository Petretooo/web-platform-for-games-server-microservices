package com.platform.hangman.repository.gameroom;

import com.platform.hangman.model.HangmanGameRoom;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
