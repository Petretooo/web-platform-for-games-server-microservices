package com.platform.dotsandboxes.repository.edge;

import com.platform.dotsandboxes.model.Edge;
import java.util.List;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;

/**
 * The persistence access to the edges of the boards: the per-game line nodes of the board graph,
 * each connecting two dots and bounding one box.
 */
public interface EdgeRepository extends Neo4jRepository<Edge, String> {

  /**
   * Finds the ids of every edge of one game by walking the board graph: game → box → edge.
   *
   * @param id the id of the game whose edge ids are read
   * @return the ids of the edges of the game
   */
  @Query(
      "MATCH (:Game {id: $id})-[:HAS_BOX]->(box:Box)<-[:BOUNDS]-(edge:Edge) "
          + "RETURN edge.edgeId AS edgeId")
  List<String> findEdgeIdsByGameId(@Param("id") String id);

  /**
   * Finds every edge of one game, fully materialised — the {@code BOUNDS}, {@code FROM} and
   * {@code TO} relationships included. A custom {@code RETURN edge} query maps only the node
   * properties, leaving the relationships null, so the ids are read first and the entities are
   * loaded through the CRUD read path, which expands the relationship graph.
   *
   * @param id the id of the game whose edges are read
   * @return the edges of the game
   */
  default List<Edge> findAllByGameId(String id) {

    List<String> edgeIds = findEdgeIdsByGameId(id);

    if (edgeIds.isEmpty()) {
      return List.of();
    }

    return findAllById(edgeIds);
  }
}
