package com.platform.aggregation.service.consumer;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.model.Stats;
import com.platform.aggregation.repository.StatsRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stats service backed by the JPA repository: every persisted row counts one game event, and reads
 * aggregate the rows by title and mode with a SQL {@code GROUP BY} (DB-04) instead of loading
 * every row and grouping in memory.
 */
@Service
@Transactional(readOnly = true)
public class StatsServiceImpl implements StatsService {

  /**
   * Repository persisting and retrieving the stats rows.
   */
  private final StatsRepository statsRepository;

  /**
   * Constructs the stats service over the repository storing the stats rows.
   *
   * @param statsRepository the repository storing and retrieving stats rows
   */
  public StatsServiceImpl(StatsRepository statsRepository) {
    this.statsRepository = statsRepository;
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void saveStats(Stats stats) {
    statsRepository.save(stats);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<StatsDto> findAll() {
    return statsRepository.findAggregatedStats();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<StatsDto> findAllByGameTitle(String gameTitle) {
    return statsRepository.findAggregatedStatsByGameTitle(gameTitle);
  }
}
