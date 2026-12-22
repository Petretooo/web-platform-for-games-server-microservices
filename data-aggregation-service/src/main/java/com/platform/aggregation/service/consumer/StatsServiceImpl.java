package com.platform.aggregation.service.consumer;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.model.Stats;
import com.platform.aggregation.repository.StatsRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stats service backed by the JPA repository: every persisted row counts one game event, and reads
 * group the rows by title and mode, summing the popularity counters into one dto per group.
 */
@Service
@Transactional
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
  @Override
  public void saveStats(Stats stats) {
    statsRepository.save(stats);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<StatsDto> findAll() {
    return calculatePopularity(mapToStatsDtos(statsRepository.findAll()));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<StatsDto> findAllByGameTitle(String gameTitle) {
    return calculatePopularity(mapToStatsDtos(statsRepository.findAllByGameTitle(gameTitle)));
  }

  private List<StatsDto> mapToStatsDtos(List<Stats> storedStats) {

    List<StatsDto> retrievedStats = storedStats.stream().map(this::mapToStatsDto).toList();
    return retrievedStats;
  }

  private List<StatsDto> calculatePopularity(List<StatsDto> retrievedStats) {

    Map<String, List<StatsDto>> groupedByTitle =
        retrievedStats.stream().collect(Collectors.groupingBy(StatsDto::gameTitle));

    List<StatsDto> calculatedStats = new ArrayList<>();
    groupedByTitle.forEach(
        (title, titleStats) -> calculateStatsForMode(titleStats, calculatedStats));
    return calculatedStats;
  }

  private void calculateStatsForMode(List<StatsDto> titleStats, List<StatsDto> calculatedStats) {

    Map<String, List<StatsDto>> groupedByMode =
        titleStats.stream().collect(Collectors.groupingBy(StatsDto::gameMode));
    groupedByMode.forEach((mode, modeStats) -> sumPopularity(modeStats, calculatedStats));
  }

  private void sumPopularity(List<StatsDto> modeStats, List<StatsDto> calculatedStats) {
    if (modeStats.isEmpty()) {
      return;
    }

    int popularitySum = modeStats.stream().map(StatsDto::popularityCounter).reduce(0, Integer::sum);

    StatsDto firstStats = modeStats.getFirst();
    calculatedStats.add(new StatsDto(firstStats.gameTitle(), firstStats.gameMode(), popularitySum));
  }

  private StatsDto mapToStatsDto(Stats stats) {

    return StatsDto.from(stats);
  }
}
