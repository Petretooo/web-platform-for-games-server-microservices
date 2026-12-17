package aggregation.service.consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import aggregation.dto.StatsDto;
import aggregation.model.Stats;
import aggregation.repository.StatsRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link StatsServiceImpl}: persisting counted rows and the read-side aggregation —
 * popularity summed per game title and mode, in insertion order.
 */
@ExtendWith(MockitoExtension.class)
class StatsServiceImplTest {

  private static final String TITLE_TICTACTOE = "TICTACTOE";

  private static final String TITLE_HANGMAN = "HANGMAN";

  private static final String MODE_MULTIPLAYER = "MULTIPLAYER";

  private static final String MODE_SINGLEPLAYER = "SINGLEPLAYER";

  private static final int COUNTER_TWO = 2;

  private static final int COUNTER_THREE = 3;

  private static final int COUNTER_FOUR = 4;

  private static final int COUNTER_FIVE = 5;

  private static final int COUNTER_SEVEN = 7;

  private static final int SUM_OF_TWO_AND_THREE = 5;

  private static final int NO_STATS = 0;

  private static final int THREE_GROUPS = 3;

  private static final int TWO_GROUPS = 2;

  private static final int SINGLE_GROUP = 1;

  private static final int FIRST_INDEX = 0;

  @Mock private StatsRepository statsRepository;

  @InjectMocks private StatsServiceImpl statsService;

  @Test
  void testSaveStatsPersistsTheCountedRow() {

    Stats countedStats = statsRow(TITLE_TICTACTOE, MODE_MULTIPLAYER, COUNTER_TWO);

    statsService.saveStats(countedStats);

    verify(statsRepository).save(countedStats);
  }

  @Test
  void testFindAllSumsThePopularityPerTitleAndMode() {

    Stats firstRow = statsRow(TITLE_TICTACTOE, MODE_MULTIPLAYER, COUNTER_TWO);
    Stats secondRow = statsRow(TITLE_TICTACTOE, MODE_MULTIPLAYER, COUNTER_THREE);
    Stats thirdRow = statsRow(TITLE_TICTACTOE, MODE_SINGLEPLAYER, COUNTER_FOUR);
    Stats fourthRow = statsRow(TITLE_HANGMAN, MODE_MULTIPLAYER, COUNTER_FIVE);
    List<Stats> storedStats = List.of(firstRow, secondRow, thirdRow, fourthRow);
    when(statsRepository.findAll()).thenReturn(storedStats);

    List<StatsDto> aggregatedStats = statsService.findAll();

    verify(statsRepository).findAll();
    int groupCount = aggregatedStats.size();
    assertThat(groupCount).isEqualTo(THREE_GROUPS);

    StatsDto tictactoeMultiplayer = findGroup(aggregatedStats, TITLE_TICTACTOE, MODE_MULTIPLAYER);
    int firstPopularity = tictactoeMultiplayer.getPopularityCounter();
    assertThat(firstPopularity).isEqualTo(SUM_OF_TWO_AND_THREE);

    StatsDto tictactoeSingleplayer = findGroup(aggregatedStats, TITLE_TICTACTOE, MODE_SINGLEPLAYER);
    int secondPopularity = tictactoeSingleplayer.getPopularityCounter();
    assertThat(secondPopularity).isEqualTo(COUNTER_FOUR);

    StatsDto hangmanMultiplayer = findGroup(aggregatedStats, TITLE_HANGMAN, MODE_MULTIPLAYER);
    int thirdPopularity = hangmanMultiplayer.getPopularityCounter();
    assertThat(thirdPopularity).isEqualTo(COUNTER_FIVE);
  }

  @Test
  void testFindAllByGameTitleSumsThePopularityOfTheTitle() {

    Stats firstRow = statsRow(TITLE_TICTACTOE, MODE_MULTIPLAYER, COUNTER_TWO);
    Stats secondRow = statsRow(TITLE_TICTACTOE, MODE_MULTIPLAYER, COUNTER_THREE);
    Stats thirdRow = statsRow(TITLE_TICTACTOE, MODE_SINGLEPLAYER, COUNTER_SEVEN);
    List<Stats> storedStats = List.of(firstRow, secondRow, thirdRow);
    when(statsRepository.findAllByGameTitle(TITLE_TICTACTOE)).thenReturn(storedStats);

    List<StatsDto> aggregatedStats = statsService.findAllByGameTitle(TITLE_TICTACTOE);

    verify(statsRepository).findAllByGameTitle(TITLE_TICTACTOE);
    int groupCount = aggregatedStats.size();
    assertThat(groupCount).isEqualTo(TWO_GROUPS);

    StatsDto multiplayerGroup = findGroup(aggregatedStats, TITLE_TICTACTOE, MODE_MULTIPLAYER);
    int multiplayerPopularity = multiplayerGroup.getPopularityCounter();
    assertThat(multiplayerPopularity).isEqualTo(SUM_OF_TWO_AND_THREE);

    StatsDto singleplayerGroup = findGroup(aggregatedStats, TITLE_TICTACTOE, MODE_SINGLEPLAYER);
    int singleplayerPopularity = singleplayerGroup.getPopularityCounter();
    assertThat(singleplayerPopularity).isEqualTo(COUNTER_SEVEN);
  }

  @Test
  void testFindAllOnAnEmptyRepositoryAggregatesNothing() {

    List<Stats> noStoredStats = List.of();
    when(statsRepository.findAll()).thenReturn(noStoredStats);

    List<StatsDto> aggregatedStats = statsService.findAll();

    verify(statsRepository).findAll();
    int groupCount = aggregatedStats.size();
    assertThat(groupCount).isEqualTo(NO_STATS);
  }

  @Test
  void testFindAllByGameTitleOnAnEmptyResultAggregatesNothing() {

    List<Stats> noStoredStats = List.of();
    when(statsRepository.findAllByGameTitle(TITLE_HANGMAN)).thenReturn(noStoredStats);

    List<StatsDto> aggregatedStats = statsService.findAllByGameTitle(TITLE_HANGMAN);

    verify(statsRepository).findAllByGameTitle(TITLE_HANGMAN);
    int groupCount = aggregatedStats.size();
    assertThat(groupCount).isEqualTo(NO_STATS);
  }

  @Test
  void testFindAllOnASingleRowKeepsTheRowAsItsOwnGroup() {

    Stats onlyRow = statsRow(TITLE_HANGMAN, MODE_SINGLEPLAYER, COUNTER_FIVE);
    List<Stats> storedStats = List.of(onlyRow);
    when(statsRepository.findAll()).thenReturn(storedStats);

    List<StatsDto> aggregatedStats = statsService.findAll();

    int groupCount = aggregatedStats.size();
    assertThat(groupCount).isEqualTo(SINGLE_GROUP);

    StatsDto singleGroup = aggregatedStats.get(FIRST_INDEX);
    int popularity = singleGroup.getPopularityCounter();
    assertThat(popularity).isEqualTo(COUNTER_FIVE);
  }

  /**
   * Builds one counted stats row with the given title, mode and popularity counter.
   */
  private static Stats statsRow(String gameTitle, String gameMode, int popularityCounter) {

    Stats stats = new Stats();
    stats.setGameTitle(gameTitle);
    stats.setGameMode(gameMode);
    stats.setPopularityCounter(popularityCounter);
    return stats;
  }

  /**
   * Finds the aggregated group of one title and mode among the returned stats. The groups come
   * back in the order the grouping map iterates them, so the test looks each group up by its key
   * instead of by position.
   */
  private static StatsDto findGroup(
      List<StatsDto> aggregatedStats, String gameTitle, String gameMode) {

    StatsDto matchingGroup = null;
    for (StatsDto statsDto : aggregatedStats) {
      boolean titleMatches = statsDto.getGameTitle().equals(gameTitle);
      boolean modeMatches = statsDto.getGameMode().equals(gameMode);
      boolean groupMatches = titleMatches && modeMatches;
      if (groupMatches) {
        matchingGroup = statsDto;
      }
    }
    return matchingGroup;
  }
}
