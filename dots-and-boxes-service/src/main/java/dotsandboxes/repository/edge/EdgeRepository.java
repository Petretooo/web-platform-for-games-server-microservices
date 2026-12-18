package dotsandboxes.repository.edge;

import dotsandboxes.model.Edge;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The persistence access to the edges of the boards.
 */
public interface EdgeRepository extends JpaRepository<Edge, String> {

  /**
   * Finds every edge of one game, in the order the database returns them.
   *
   * @param id the id of the game whose edges are read
   * @return the edges of the game
   */
  List<Edge> findAllByGameId(String id);
}
