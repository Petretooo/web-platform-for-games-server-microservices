package dotsandboxes.repository.gamebox;

import dotsandboxes.model.GameBox;
import dotsandboxes.model.GameBoxId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The persistence access to the box join rows of the games: who owns which box.
 */
public interface GameBoxRepository extends JpaRepository<GameBox, GameBoxId> {

  /**
   * Finds every box row of one game.
   *
   * @param gameId the id of the game whose box rows are read
   * @return the box rows of the game
   */
  List<GameBox> findAllByGameId(String gameId);
}
