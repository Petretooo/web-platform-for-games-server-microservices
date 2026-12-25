package com.platform.tictactoe.repository.acceptedmove;

import com.platform.tictactoe.model.AcceptedMove;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * The Spring Data repository persisting accepted moves for idempotency (GAME-14).
 */
@Repository
public interface AcceptedMoveRepository extends JpaRepository<AcceptedMove, String> {

  /**
   * Finds the stored result of one move idempotency key inside one room.
   *
   * @param gameRoomId the id of the room the move was played in
   * @param moveId the client-generated idempotency key
   * @return the stored accepted move, empty when the key was never accepted
   */
  Optional<AcceptedMove> findByGameRoomIdAndMoveId(String gameRoomId, String moveId);
}
