package com.platform.hangman.repository.game;

import com.platform.hangman.model.HangmanGame;
import java.util.List;

/**
 * The hand-written data access over the hangman games: lookup, deletion and the running-games
 * query used by the running-games endpoint.
 */
public interface HangmanGameDao {

  /**
   * Finds one game by its database id.
   *
   * @param id the database id of the game
   * @return the game, or {@code null} when no game has the id
   */
  HangmanGame get(String id);

  /**
   * Finds one game by its database id under a pessimistic write lock (GAME-11), so concurrent
   * letter submissions serialize on the game row instead of losing each other's tries.
   * Only for write transactions.
   *
   * @param id the database id of the game
   * @return the game, or {@code null} when no game has the id
   */
  HangmanGame getForUpdate(String id);

  /**
   * Deletes the game with the given id.
   *
   * @param gameId the id of the game to delete
   */
  void remove(String gameId);

  /**
   * Lists the games that are still running: games whose stats row has no end date yet.
   *
   * @return the running games
   */
  List<HangmanGame> getRunningGames();
}
