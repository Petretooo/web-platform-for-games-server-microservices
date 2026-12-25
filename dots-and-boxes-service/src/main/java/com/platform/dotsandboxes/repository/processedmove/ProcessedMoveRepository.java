package com.platform.dotsandboxes.repository.processedmove;

import com.platform.dotsandboxes.model.ProcessedMove;
import java.util.Optional;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.stereotype.Repository;

/**
 * The persistence access to accepted moves for idempotency (GAME-14).
 */
@Repository
public interface ProcessedMoveRepository extends Neo4jRepository<ProcessedMove, String> {

  /**
   * Finds the stored result of one move idempotency key inside one room.
   *
   * @param gameRoomId the id of the room the move was played in
   * @param moveId the client-generated idempotency key
   * @return the stored processed move, empty when the key was never accepted
   */
  Optional<ProcessedMove> findByGameRoomIdAndMoveId(String gameRoomId, String moveId);
}
