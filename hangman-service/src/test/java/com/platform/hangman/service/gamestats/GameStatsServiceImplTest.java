package com.platform.hangman.service.gamestats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.repository.gamestats.GameStatsDao;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.util.GameStatus;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class GameStatsServiceImplTest {

  private static final String GAME_ID = "gameId";
  private static final String GAME_STATS_ID = "gameStatsId";

  private static final String NOT_FOUND_MESSAGE = "Game stats not found: " + GAME_STATS_ID;

  private static final String WIN_RESULT = "win";
  private static final String GAME_OVER_RESULT = "gameover";

  private static final int NUMBER_TRIES_3 = 3;
  private static final int NUMBER_TRIES_2 = 2;

  private static final int EXPECTED_WRONG_TRIES_3 = 2;
  private static final int EXPECTED_WRONG_TRIES_2 = 3;

  @Mock private GameStatsDao gameStatsDao;

  @Mock private HangmanGameService gameService;

  @InjectMocks private GameStatsServiceImpl gameStatsService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldGetGameStats() {

    HangmanGameStats expectedStats = new HangmanGameStats();

    when(gameStatsDao.findByGameId(GAME_ID)).thenReturn(expectedStats);

    HangmanGameStats result = gameStatsService.getGameStats(GAME_ID);

    assertNotNull(result);
    assertEquals(expectedStats, result);
  }

  @Test
  void shouldSaveGameStats() {

    HangmanGame game = new HangmanGame();

    // The stats entity is value-compared (@Data equals), so the saved object matches the
    // expected start and game even though the service builds it internally.
    HangmanGameStats expectedStats = new HangmanGameStats();
    expectedStats.setGameStart(LocalDate.now());
    expectedStats.setGame(game);

    HangmanGameStats result = gameStatsService.saveGameStats(game);

    verify(gameStatsDao, times(1)).save(expectedStats);

    assertNotNull(result);
    assertEquals(expectedStats, result);
  }

  @Test
  void shouldDeleteGameStats() {

    HangmanGameStats stat = new HangmanGameStats();
    when(gameStatsDao.findById(GAME_STATS_ID)).thenReturn(Optional.of(stat));

    gameStatsService.deleteGameStats(GAME_STATS_ID);

    verify(gameStatsDao, times(1)).delete(stat);
  }

  @Test
  void shouldThrowWhenDeleteGameStatsMissing() {

    when(gameStatsDao.findById(GAME_STATS_ID)).thenReturn(Optional.empty());

    EntityNotFoundException exception =
        assertThrows(
            EntityNotFoundException.class, () -> gameStatsService.deleteGameStats(GAME_STATS_ID));

    assertEquals(NOT_FOUND_MESSAGE, exception.getMessage());
  }

  @Test
  void shouldUpdateGameStatsWhenWon() {

    HangmanGameStats gameStat = new HangmanGameStats();
    HangmanGame game = new HangmanGame();
    game.setNumberTries(NUMBER_TRIES_3);

    when(gameService.getResultWord(GAME_ID)).thenReturn(WIN_RESULT);
    when(gameStatsDao.findByGameId(GAME_ID)).thenReturn(gameStat);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    HangmanGameStats result = gameStatsService.updateGameStats(GAME_ID);

    assertNotNull(result);
    assertEquals(LocalDate.now(), result.getGameEnd());
    assertEquals(EXPECTED_WRONG_TRIES_3, result.getWrongTries());
    assertEquals(true, result.isWordFound());
    assertEquals(GameStatus.WON.name(), result.getGameResult());
  }

  @Test
  void shouldUpdateGameStatsWhenLost() {

    HangmanGameStats gameStat = new HangmanGameStats();
    HangmanGame game = new HangmanGame();
    game.setNumberTries(NUMBER_TRIES_3);

    when(gameService.getResultWord(GAME_ID)).thenReturn(GAME_OVER_RESULT);
    when(gameStatsDao.findByGameId(GAME_ID)).thenReturn(gameStat);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    HangmanGameStats result = gameStatsService.updateGameStats(GAME_ID);

    assertNotNull(result);
    assertEquals(EXPECTED_WRONG_TRIES_3, result.getWrongTries());
    assertEquals(false, result.isWordFound());
    assertEquals(GameStatus.LOST.name(), result.getGameResult());
  }

  @Test
  void shouldUpdateGameStatsByStatus() {

    GameStatus status = GameStatus.START;
    HangmanGameStats gameStat = new HangmanGameStats();
    HangmanGame game = new HangmanGame();
    game.setNumberTries(NUMBER_TRIES_2);

    when(gameStatsDao.findByGameId(GAME_ID)).thenReturn(gameStat);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    HangmanGameStats result = gameStatsService.updateGameStatsByStatus(GAME_ID, status);

    assertNotNull(result);
    assertEquals(LocalDate.now(), result.getGameEnd());
    assertEquals(EXPECTED_WRONG_TRIES_2, result.getWrongTries());
    assertEquals(false, result.isWordFound());
    assertEquals(GameStatus.START.name(), result.getGameResult());
  }
}
