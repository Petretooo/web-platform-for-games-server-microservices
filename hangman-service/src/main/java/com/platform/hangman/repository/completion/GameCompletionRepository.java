package com.platform.hangman.repository.completion;

import com.platform.hangman.model.GameCompletion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The Spring Data repository over the hangman completion ledger (GAME-15).
 */
public interface GameCompletionRepository extends JpaRepository<GameCompletion, String> {

  /**
   * Finds the completion recorded for one game.
   *
   * @param gameId the database id of the game
   * @return the completion, or empty when the game has not completed yet
   */
  Optional<GameCompletion> findByGameId(String gameId);

  /**
   * Lists the completion events no downstream projection has consumed yet.
   *
   * @return the unpublished completion events, oldest first
   */
  List<GameCompletion> findByPublishedFalseOrderByCompletedAtAsc();
}
