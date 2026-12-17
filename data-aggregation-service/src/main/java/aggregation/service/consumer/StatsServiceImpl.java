package aggregation.service.consumer;

import aggregation.dto.StatsDto;
import aggregation.model.Stats;
import aggregation.repository.StatsRepository;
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

    List<Stats> storedStats = statsRepository.findAll();
    List<StatsDto> retrievedStats = mapToStatsDtos(storedStats);
    return calculatePopularity(retrievedStats);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<StatsDto> findAllByGameTitle(String gameTitle) {

    List<Stats> storedStats = statsRepository.findAllByGameTitle(gameTitle);
    List<StatsDto> retrievedStats = mapToStatsDtos(storedStats);
    return calculatePopularity(retrievedStats);
  }

  /**
   * Maps persisted rows to their dtos.
   *
   * @param storedStats the rows to map
   * @return the dto of every row
   */
  private List<StatsDto> mapToStatsDtos(List<Stats> storedStats) {

    List<StatsDto> retrievedStats = storedStats.stream().map(this::mapToStatsDto).toList();
    return retrievedStats;
  }

  /**
   * Groups the dtos by title and mode and sums the popularity counters into one dto per group,
   * keeping the insertion order of titles and modes.
   *
   * @param retrievedStats the dtos mapped from the persisted rows
   * @return one dto per title-and-mode group carrying the summed popularity
   */
  private List<StatsDto> calculatePopularity(List<StatsDto> retrievedStats) {

    Map<String, List<StatsDto>> groupedByTitle =
        retrievedStats.stream().collect(Collectors.groupingBy(StatsDto::getGameTitle));

    List<StatsDto> calculatedStats = new ArrayList<>();
    groupedByTitle.forEach(
        (title, titleStats) -> calculateStatsForMode(titleStats, calculatedStats));
    return calculatedStats;
  }

  /**
   * Sums the popularity of every mode group of one title.
   *
   * @param titleStats the dtos of one title
   * @param calculatedStats the accumulator collecting the summed dtos
   */
  private void calculateStatsForMode(List<StatsDto> titleStats, List<StatsDto> calculatedStats) {

    Map<String, List<StatsDto>> groupedByMode =
        titleStats.stream().collect(Collectors.groupingBy(StatsDto::getGameMode));
    groupedByMode.forEach((mode, modeStats) -> sumPopularity(modeStats, calculatedStats));
  }

  /**
   * Sums the popularity counters of one mode group into its first dto and collects it.
   *
   * @param modeStats the dtos of one title-and-mode group
   * @param calculatedStats the accumulator collecting the summed dtos
   */
  private void sumPopularity(List<StatsDto> modeStats, List<StatsDto> calculatedStats) {

    boolean modeStatsPresent = !modeStats.isEmpty();
    if (!modeStatsPresent) {
      return;
    }

    int popularitySum =
        modeStats.stream().map(StatsDto::getPopularityCounter).reduce(0, Integer::sum);

    StatsDto firstStats = modeStats.get(0);
    firstStats.setPopularityCounter(popularitySum);
    calculatedStats.add(firstStats);
  }

  /**
   * Maps one persisted row to its dto.
   *
   * @param stats the row to map
   * @return the dto carrying the title, mode and popularity counter of the row
   */
  private StatsDto mapToStatsDto(Stats stats) {

    StatsDto dto = new StatsDto();
    dto.setGameTitle(stats.getGameTitle());
    dto.setGameMode(stats.getGameMode());
    dto.setPopularityCounter(stats.getPopularityCounter());
    return dto;
  }
}
