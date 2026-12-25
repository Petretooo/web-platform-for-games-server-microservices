package com.platform.hangman.service.completion;

import com.platform.hangman.model.GameCompletion;
import com.platform.hangman.util.GameStatus;
import java.util.List;

/**
 * The single completion transaction of a hangman game (GAME-15): the game stats, the user stats,
 * the leaderboard entry and the completion ledger/outbox row are persisted atomically, so a
 * failure anywhere rolls the whole completion back and a replay never applies it twice.
 *
 * <p>Both the standalone game flow and the multiplayer match flow complete through this service;
 * controllers and match finalization no longer orchestrate the stats/rank steps themselves.
 * Downstream projections (data aggregation, ratings) consume the outbox rows returned by
 * {@link #findUnpublished()} instead of re-deriving completion from the stats tables.
 */
public interface GameCompletionService {

  /**
   * Completes one finished standalone game, deriving the outcome from the game's result word.
   *
   * @param gameId the id of the finished game
   * @return the completion recorded for the game, existing when it already completed
   */
  GameCompletion completeGame(String gameId);

  /**
   * Completes one finished game with the given outcome.
   *
   * @param gameId the id of the finished game
   * @param status the outcome of the game
   * @return the completion recorded for the game, existing when it already completed
   */
  GameCompletion completeGame(String gameId, GameStatus status);

  /**
   * Lists the completion events no downstream projection has consumed yet.
   *
   * @return the unpublished completion events, oldest first
   */
  List<GameCompletion> findUnpublished();

  /**
   * Marks one completion event as consumed by a downstream projection.
   *
   * @param completionId the id of the completion to mark
   */
  void markPublished(String completionId);
}
