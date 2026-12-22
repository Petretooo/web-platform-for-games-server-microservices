package com.platform.dotsandboxes.repository.box;

import com.platform.dotsandboxes.model.Box;
import java.util.List;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;

/**
 * The persistence access to the boxes of the boards: the per-game square nodes of the board
 * graph, each hanging off its game via the {@code HAS_BOX} relationship.
 */
public interface BoxRepository extends Neo4jRepository<Box, String> {

  /**
   * Finds every box of one game by walking the {@code HAS_BOX} relationships out of the game
   * node.
   *
   * @param gameId the id of the game whose boxes are read
   * @return the boxes of the game
   */
  @Query("MATCH (:Game {id: $gameId})-[:HAS_BOX]->(box:Box) RETURN box")
  List<Box> findByGameId(@Param("gameId") String gameId);
}
