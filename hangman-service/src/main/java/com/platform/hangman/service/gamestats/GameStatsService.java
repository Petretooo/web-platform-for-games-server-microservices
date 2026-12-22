package com.platform.hangman.service.gamestats;

import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.util.GameStatus;

/**
 * The contract for the hangman game stats: recording the stats of a game, reading them back and
 * updating them when the game finishes.
 */
public interface GameStatsService {

  /**
   * Records the opening stats of one game.
   *
   * @param game the game to record the stats of
   * @return the recorded stats
   */
  HangmanGameStats saveGameStats(HangmanGame game);

  /**
   * Deletes the stats row with the given id.
   *
   * @param gameStatsId the id of the stats row to delete
   */
  void deleteGameStats(String gameStatsId);

  /**
   * Updates the stats of one game when the game finishes, recording the result.
   *
   * @param gameId the id of the game whose stats to update
   * @return the updated stats
   */
  HangmanGameStats updateGameStats(String gameId);

  /**
   * Updates the stats of one game to the given status.
   *
   * @param gameId the id of the game whose stats to update
   * @param status the status to record
   * @return the updated stats
   */
  HangmanGameStats updateGameStatsBuStatus(String gameId, GameStatus status);

  /**
   * Returns the stats recorded for one game.
   *
   * @param gameId the id of the game to read
   * @return the stats of the game, or null when none were recorded
   */
  HangmanGameStats getGameStats(String gameId);
}
