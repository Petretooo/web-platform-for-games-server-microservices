package com.platform.aggregation.service.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.model.Stats;
import com.platform.aggregation.repository.StatsRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link StatsServiceImpl}: persisting counted rows and the read-side aggregation —
 * popularity summed per game title and mode by the repository's SQL {@code GROUP BY} (DB-04),
 * never by loading rows into memory.
 */
@ExtendWith(MockitoExtension.class)
class StatsServiceImplTest {

  private static final String TITLE_TICTACTOE = "TICTACTOE";

  private static final String TITLE_HANGMAN = "HANGMAN";

  private static final String MODE_MULTIPLAYER = "MULTIPLAYER";

  private static final String MODE_SINGLEPLAYER = "SINGLEPLAYER";

  private static final long COUNTER_FOUR = 4L;

  private static final long COUNTER_FIVE = 5L;

  private static final long COUNTER_SEVEN = 7L;

  private static final long SUM_OF_TWO_AND_THREE = 5L;

  private static final int THREE_GROUPS = 3;

  private static final int TWO_GROUPS = 2;

  private static final int SINGLE_GROUP = 1;

  private static final int FIRST_INDEX = 0;

  @Mock private StatsRepository statsRepository;

  @InjectMocks private StatsServiceImpl statsService;

  @Test
  void testSaveStatsPersistsTheCountedRow() {

    Stats countedStats = statsRow(TITLE_TICTACTOE, MODE_MULTIPLAYER, 2L);

    statsService.saveStats(countedStats);

    verify(statsRepository).save(countedStats);
  }

  @Test
  void testFindAllReturnsTheRepositoryAggregation() {

    List<StatsDto> aggregated =
        List.of(
            new StatsDto(TITLE_TICTACTOE, MODE_MULTIPLAYER, SUM_OF_TWO_AND_THREE),
            new StatsDto(TITLE_TICTACTOE, MODE_SINGLEPLAYER, COUNTER_FOUR),
            new StatsDto(TITLE_HANGMAN, MODE_MULTIPLAYER, COUNTER_FIVE));
    when(statsRepository.findAggregatedStats()).thenReturn(aggregated);

    List<StatsDto> result = statsService.findAll();

    verify(statsRepository).findAggregatedStats();
    assertThat(result).isEqualTo(aggregated);
    assertThat(result).hasSize(THREE_GROUPS);
  }

  @Test
  void testFindAllByGameTitleReturnsTheRepositoryAggregationForTheTitle() {

    List<StatsDto> aggregated =
        List.of(
            new StatsDto(TITLE_TICTACTOE, MODE_MULTIPLAYER, SUM_OF_TWO_AND_THREE),
            new StatsDto(TITLE_TICTACTOE, MODE_SINGLEPLAYER, COUNTER_SEVEN));
    when(statsRepository.findAggregatedStatsByGameTitle(TITLE_TICTACTOE)).thenReturn(aggregated);

    List<StatsDto> result = statsService.findAllByGameTitle(TITLE_TICTACTOE);

    verify(statsRepository).findAggregatedStatsByGameTitle(TITLE_TICTACTOE);
    assertThat(result).isEqualTo(aggregated);
    assertThat(result).hasSize(TWO_GROUPS);
  }

  @Test
  void testFindAllOnAnEmptyRepositoryAggregatesNothing() {

    when(statsRepository.findAggregatedStats()).thenReturn(List.of());

    List<StatsDto> result = statsService.findAll();

    verify(statsRepository).findAggregatedStats();
    assertThat(result).isEmpty();
  }

  @Test
  void testFindAllByGameTitleOnAnEmptyResultAggregatesNothing() {

    when(statsRepository.findAggregatedStatsByGameTitle(TITLE_HANGMAN)).thenReturn(List.of());

    List<StatsDto> result = statsService.findAllByGameTitle(TITLE_HANGMAN);

    verify(statsRepository).findAggregatedStatsByGameTitle(TITLE_HANGMAN);
    assertThat(result).isEmpty();
  }

  @Test
  void testFindAllOnASingleRowKeepsTheRowAsItsOwnGroup() {

    List<StatsDto> aggregated =
        List.of(new StatsDto(TITLE_HANGMAN, MODE_SINGLEPLAYER, COUNTER_FIVE));
    when(statsRepository.findAggregatedStats()).thenReturn(aggregated);

    List<StatsDto> result = statsService.findAll();

    assertThat(result).hasSize(SINGLE_GROUP);
    assertThat(result.get(FIRST_INDEX).popularityCounter()).isEqualTo(COUNTER_FIVE);
  }

  @Test
  void testFindAllKeepsSumsBeyondTheIntRange() {

    // A group whose popularity exceeds Integer.MAX_VALUE must not overflow (DB-04).
    long beyondIntRange = (long) Integer.MAX_VALUE + 1L;
    List<StatsDto> aggregated =
        List.of(new StatsDto(TITLE_TICTACTOE, MODE_MULTIPLAYER, beyondIntRange));
    when(statsRepository.findAggregatedStats()).thenReturn(aggregated);

    List<StatsDto> result = statsService.findAll();

    assertThat(result.get(FIRST_INDEX).popularityCounter()).isEqualTo(beyondIntRange);
  }

  private static Stats statsRow(String gameTitle, String gameMode, long popularityCounter) {

    Stats stats = new Stats();
    stats.setGameTitle(gameTitle);
    stats.setGameMode(gameMode);
    stats.setPopularityCounter(popularityCounter);
    return stats;
  }
}
