package com.platform.hangman.dto;

import com.platform.hangman.model.Ranking;
import java.time.LocalDate;

/**
 * One row of the hangman leaderboard as sent to clients (API-01).
 * Immutable; only the username travels on the wire — the full user
 * object is never serialized. Built from a persisted {@link Ranking}
 * through the {@link #fromRanking} factory.
 *
 * @param id the database identifier of the rank entry
 * @param idUserRank the id of the user the rank entry belongs to
 * @param username the username of the ranked user
 * @param word the word the user solved to earn the score
 * @param score the score the user earned
 * @param date the date the score was earned
 */
public record RankingDto(
    String id, String idUserRank, String username, String word, int score, LocalDate date) {

  /**
   * Builds the wire row from a persisted ranking, copying the username of its user.
   *
   * @param rank the persisted ranking to convert
   * @return the leaderboard row for the ranking
   */
  public static RankingDto fromRanking(Ranking rank) {

    return new RankingDto(
        rank.getId(),
        rank.getIdUserRank(),
        rank.getUser().getUsername(),
        rank.getWord(),
        rank.getScore(),
        rank.getDate());
  }
}
