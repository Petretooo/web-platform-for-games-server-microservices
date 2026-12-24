package com.platform.aggregation.dto;

import com.platform.aggregation.model.Stats;

/**
 * The aggregated stats of one game title and mode, served by the
 * stats API with the popularity counters of the group summed.
 * Immutable (API-01); built by an explicit mapper from the persisted
 * {@link Stats}.
 *
 * @param gameTitle the game the aggregated rows belong to
 * @param gameMode the game mode the aggregated rows happened in
 * @param popularityCounter popularity summed over the title-and-mode group
 */
public record StatsDto(String gameTitle, String gameMode, long popularityCounter) {

  /**
   * Maps a persisted stats row to its aggregated representation.
   *
   * @param stats the persisted row to map
   * @return the aggregated representation
   */
  public static StatsDto from(Stats stats) {

    return new StatsDto(stats.getGameTitle(), stats.getGameMode(), stats.getPopularityCounter());
  }
}
