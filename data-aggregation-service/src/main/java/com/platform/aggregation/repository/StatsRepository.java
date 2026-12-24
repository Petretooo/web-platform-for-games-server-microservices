package com.platform.aggregation.repository;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.model.Stats;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * JPA repository of the counted stats rows. Aggregates are computed by SQL {@code GROUP BY} (DB-04)
 * instead of loading every row and grouping in memory, and the summed popularity is a {@code long}
 * so large volumes cannot overflow an {@code int}.
 */
@Repository
public interface StatsRepository extends JpaRepository<Stats, String> {

  /**
   * Returns every persisted row of the game with the given title.
   *
   * @param gameTitle the title of the game to look up
   * @return the rows of the title
   */
  List<Stats> findAllByGameTitle(String gameTitle);

  /**
   * Returns the popularity summed per game title and mode over every persisted row, ordered by
   * title then mode.
   *
   * @return one dto per title-and-mode group
   */
  @Query(
      "SELECT new com.platform.aggregation.dto.StatsDto(s.gameTitle, s.gameMode,"
          + " SUM(s.popularityCounter)) FROM Stats s"
          + " GROUP BY s.gameTitle, s.gameMode ORDER BY s.gameTitle, s.gameMode")
  List<StatsDto> findAggregatedStats();

  /**
   * Returns the popularity summed per mode for the game with the given title, ordered by mode.
   *
   * @param gameTitle the title of the game to aggregate
   * @return one dto per mode group of the title
   */
  @Query(
      "SELECT new com.platform.aggregation.dto.StatsDto(s.gameTitle, s.gameMode,"
          + " SUM(s.popularityCounter)) FROM Stats s WHERE s.gameTitle = :gameTitle"
          + " GROUP BY s.gameTitle, s.gameMode ORDER BY s.gameMode")
  List<StatsDto> findAggregatedStatsByGameTitle(@Param("gameTitle") String gameTitle);
}
