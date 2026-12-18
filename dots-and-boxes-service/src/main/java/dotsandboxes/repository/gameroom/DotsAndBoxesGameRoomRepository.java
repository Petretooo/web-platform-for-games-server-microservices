package dotsandboxes.repository.gameroom;

import dotsandboxes.model.GameRoom;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * The persistence access to the game rooms: the lobbies players join and the moves they play in.
 */
@Repository
public interface DotsAndBoxesGameRoomRepository extends JpaRepository<GameRoom, String> {

  /**
   * Finds one room by its id.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, null when no such room exists
   */
  GameRoom findByGameRoomId(String gameRoomId);

  /**
   * Finds every room still accepting moves.
   *
   * @return the rooms whose {@code active} flag is true
   */
  List<GameRoom> findByActiveTrue();
}
