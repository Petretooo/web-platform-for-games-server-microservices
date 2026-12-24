package com.platform.hangman.service.gamestats;

import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.repository.gamestats.GameStatsDao;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.util.GameStatus;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The game stats of the hangman games: one stats row per game records its start, its end, the
 * tries spent wrongly and the result, and is read back for the leaderboard and the wire.
 */
@Service
@Transactional(readOnly = true)
public class GameStatsServiceImpl implements GameStatsService {

  /**
   * The number of tries every game starts with; the wrongly-spent tries are this minus the tries
   * left. Wire contract of the game rules: must not change.
   */
  static final int INITIAL_TRIES = 5;

  /**
   * The result string a won game reports. Wire contract: must not change.
   */
  static final String WIN_RESULT = "win";

  /**
   * The prefix of the error raised when the stats of a game cannot be found.
   */
  static final String NOT_FOUND_PREFIX = "Game stats not found: ";

  /**
   * The data-access object persisting and reading the stats.
   */
  private final GameStatsDao gameStatsDao;

  /**
   * The service reading the games the stats belong to.
   */
  private final HangmanGameService gameService;

  /**
   * Constructs the service over the stats DAO and the game service.
   *
   * @param gameStatsDao the data-access object persisting and reading the stats
   * @param gameService the service reading the games the stats belong to
   */
  public GameStatsServiceImpl(GameStatsDao gameStatsDao, HangmanGameService gameService) {

    this.gameStatsDao = gameStatsDao;
    this.gameService = gameService;
  }

  @Override
  public HangmanGameStats getGameStats(String gameId) {

    HangmanGameStats gameStats = this.gameStatsDao.findByGameId(gameId);
    if (gameStats == null) {
      throw new EntityNotFoundException(NOT_FOUND_PREFIX + gameId);
    }
    return gameStats;
  }

  @Transactional
  @Override
  public HangmanGameStats saveGameStats(HangmanGame game) {

    HangmanGameStats stats = new HangmanGameStats();
    stats.setGameStart(LocalDate.now());
    stats.setGame(game);
    gameStatsDao.save(stats);
    return stats;
  }

  @Transactional
  @Override
  public void deleteGameStats(String gameStatsId) {

    HangmanGameStats stat =
        gameStatsDao
            .findById(gameStatsId)
            .orElseThrow(() -> new EntityNotFoundException(NOT_FOUND_PREFIX + gameStatsId));
    gameStatsDao.delete(stat);
  }

  @Transactional
  @Override
  public HangmanGameStats updateGameStats(String gameId) {

    HangmanGameStats gameStat = gameStatsDao.findByGameId(gameId);
    HangmanGame game = gameService.getGame(gameId);

    gameStat.setGameEnd(LocalDate.now());
    gameStat.setWrongTries(INITIAL_TRIES - game.getNumberTries());

    boolean wordFound = gameService.getResultWord(gameId).equals(WIN_RESULT);
    gameStat.setWordFound(wordFound);

    if (wordFound) {
      gameStat.setGameResult(GameStatus.WON.name());
    } else {
      gameStat.setGameResult(GameStatus.LOST.name());
    }

    return gameStat;
  }

  @Transactional
  @Override
  public HangmanGameStats updateGameStatsByStatus(String gameId, GameStatus status) {

    HangmanGameStats gameStat = gameStatsDao.findByGameId(gameId);
    HangmanGame game = gameService.getGame(gameId);

    gameStat.setGameEnd(LocalDate.now());
    gameStat.setWrongTries(INITIAL_TRIES - game.getNumberTries());
    gameStat.setGameResult(status.name());

    return gameStat;
  }
}
