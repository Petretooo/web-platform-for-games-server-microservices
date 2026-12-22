package com.platform.dotsandboxes.repository.game;

import com.platform.dotsandboxes.model.Game;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * The persistence access to the played games: the root nodes of the board graphs.
 */
@Repository
public interface DotsAndBoxesGameRepository extends Neo4jRepository<Game, String> {

  /**
   * Deletes one game together with everything hanging off it — the room playing on it, its board
   * boxes, their edges and the memberships of its players — so no orphan nodes are left behind.
   * Replaces the MySQL cascade deletes the graph query performs explicitly. A player node is only
   * deleted once no other game references it: players are shared per user id.
   *
   * @param id the id of the game to delete
   */
  @Query(
      "MATCH (game:Game {id: $id}) "
          + "OPTIONAL MATCH (room:GameRoom)-[:PLAYS_ON]->(game) "
          + "OPTIONAL MATCH (game)-[:HAS_BOX]->(box:Box) "
          + "OPTIONAL MATCH (box)<-[:BOUNDS]-(edge:Edge) "
          + "OPTIONAL MATCH (game)-[:HAS_MEMBER]->(member:Player) "
          + "WITH game, room, collect(DISTINCT box) AS rawBoxes, "
          + "collect(DISTINCT edge) AS rawEdges, collect(DISTINCT member) AS rawMembers "
          + "WITH game, room, [b IN rawBoxes WHERE b IS NOT NULL] AS boxes, "
          + "[e IN rawEdges WHERE e IS NOT NULL] AS edges, "
          + "[m IN rawMembers WHERE m IS NOT NULL] AS members "
          + "DETACH DELETE game, room "
          + "FOREACH (box IN boxes | DETACH DELETE box) "
          + "FOREACH (edge IN edges | DETACH DELETE edge) "
          + "WITH members "
          + "UNWIND members AS member "
          + "WITH DISTINCT member "
          + "WHERE NOT (member)--() "
          + "DELETE member")
  void deleteGameGraph(@Param("id") String id);

  /**
   * Deletes the {@code HAS_MEMBER} relationship between one game and one player — and the player
   * node itself once no game references it any more. SDN's MERGE-based saves only upsert the
   * current members of a relationship collection: a relationship removed from the collection is
   * never deleted by a save, so a leaving room must delete its membership explicitly.
   *
   * @param id the id of the game the player leaves
   * @param userId the id of the leaving player
   */
  @Query(
      "MATCH (game:Game {id: $id})-[membership:HAS_MEMBER]->(player:Player {userId: $userId}) "
          + "DELETE membership "
          + "WITH player "
          + "WHERE NOT (player)--() "
          + "DELETE player")
  void deleteMembership(@Param("id") String id, @Param("userId") String userId);
}
