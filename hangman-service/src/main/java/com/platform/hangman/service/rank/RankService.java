package com.platform.hangman.service.rank;

import com.platform.hangman.dto.RankingDtoList;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.Ranking;
import com.platform.hangman.model.UserStats;

/**
 * The contract for the hangman leaderboard: saving a rank entry when a game finishes, removing
 * entries, and reading the top entries of all time and of the current month.
 */
public interface RankService {

  /**
   * Saves the leaderboard entry of one finished game.
   *
   * @param stat the user stats earned by the game
   * @param gameStat the game stats of the finished game
   * @return the saved ranking entry
   */
  Ranking saveRank(UserStats stat, HangmanGameStats gameStat);

  /**
   * Removes the leaderboard entry with the given id.
   *
   * @param rankId the id of the ranking entry to remove
   */
  void removeFromRank(String rankId);

  /**
   * Returns the top entries of all time, ordered by score.
   *
   * @return the ranking rows of all time
   */
  RankingDtoList getAllTimeRankings();

  /**
   * Returns the top entries of the current month, ordered by score.
   *
   * @return the ranking rows of the month
   */
  RankingDtoList getMonthlyRankings();
}
