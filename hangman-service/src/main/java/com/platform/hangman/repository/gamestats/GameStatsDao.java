package com.platform.hangman.repository.gamestats;

import com.platform.hangman.model.HangmanGameStats;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The Spring Data repository over the hangman game stats.
 */
public interface GameStatsDao extends JpaRepository<HangmanGameStats, String> {

  /**
   * Finds the stats row recorded for one game.
   *
   * @param gameId the database id of the game
   * @return the stats of the game, or {@code null} when none was recorded
   */
  HangmanGameStats findByGameId(String gameId);
}
