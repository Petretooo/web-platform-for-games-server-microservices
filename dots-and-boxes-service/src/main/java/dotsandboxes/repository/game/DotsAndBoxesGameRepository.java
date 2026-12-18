package dotsandboxes.repository.game;

import dotsandboxes.model.Game;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * The persistence access to the played games.
 */
@Repository
public interface DotsAndBoxesGameRepository extends JpaRepository<Game, String> {}
