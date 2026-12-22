package com.platform.aggregation.service.consumer;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.model.Stats;
import java.util.List;

/**
 * Aggregated stats operations: persisting the counted rows the streaming topology produces and
 * serving them with the popularity summed per game title and mode.
 */
public interface StatsService {

  /**
   * Persists one counted stats row.
   *
   * @param stats the row to persist
   */
  void saveStats(Stats stats);

  /**
   * Returns the aggregated stats of every game.
   *
   * @return the aggregated stats, popularity summed per title and mode
   */
  List<StatsDto> findAll();

  /**
   * Returns the aggregated stats of one game.
   *
   * @param gameTitle the title of the game to aggregate
   * @return the aggregated stats of the title, popularity summed per mode
   */
  List<StatsDto> findAllByGameTitle(String gameTitle);
}
