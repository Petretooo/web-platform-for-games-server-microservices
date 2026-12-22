package com.platform.hangman.service.userstats;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.UserStats;

/**
 * The contract for the per-user hangman stats: recording the stats when a game starts, updating
 * them when a game finishes and reading them back.
 */
public interface UserStatsService {

  /**
   * Returns the stats row recorded for one game stats id.
   *
   * @param gameStatsId the id of the game stats to read
   * @return the user stats recorded for the game stats
   */
  UserStats getByGameStatsId(String gameStatsId);

  /**
   * Records the opening stats of one game for the user.
   *
   * @param user the player the stats are recorded for
   * @param word the answer word of the game
   * @return the recorded user stats
   */
  UserStats saveForUser(User user, String word);

  /**
   * Updates the user stats when the game finishes, recording the earned score.
   *
   * @param game the finished game
   * @return the updated user stats
   */
  UserStats updateForGame(HangmanGame game);

  /**
   * Removes the user stats recorded for one game stats id.
   *
   * @param gameStatsId the id of the game stats whose user stats to remove
   */
  void removeByGameStatsId(String gameStatsId);
}
