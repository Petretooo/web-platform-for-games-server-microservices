package com.platform.dotsandboxes.repository.gameroom;

import com.platform.dotsandboxes.model.GameRoom;
import java.util.List;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.stereotype.Repository;

/**
 * The persistence access to the game rooms: the lobbies players join and the moves they play in,
 * stored as Neo4j nodes linked to their game via the {@code PLAYS_ON} relationship.
 */
@Repository
public interface DotsAndBoxesGameRoomRepository extends Neo4jRepository<GameRoom, String> {

  /**
   * Finds one room by its id together with the game it is played on. The room id is the entity
   * id, so the CRUD findById performs the lookup — and SDN expands the {@code PLAYS_ON}
   * relationship automatically, materialising the game for the join, leave, board and move paths.
   * A derived method must not be used here: the derived-query machinery resolves the
   * method-name subjects case-sensitively and {@code GameRoomId} never matches the field-based
   * property {@code gameRoomId}.
   *
   * @param gameRoomId the id of the room to find
   * @return the room with the given id, null when no such room exists
   */
  default GameRoom findByGameRoomId(String gameRoomId) {

    return this.findById(gameRoomId).orElse(null);
  }

  /**
   * Finds every room still accepting moves. An explicit Cypher query for the same reason as
   * above: the derived subject {@code Active} never matches the property {@code active}.
   *
   * @return the rooms whose {@code active} flag is true
   */
  @Query("MATCH (room:GameRoom {active: true}) RETURN room")
  List<GameRoom> findByActiveTrue();
}
