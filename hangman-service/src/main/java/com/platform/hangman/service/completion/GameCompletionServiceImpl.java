package com.platform.hangman.service.completion;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.hangman.model.GameCompletion;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.UserStats;
import com.platform.hangman.repository.completion.GameCompletionRepository;
import com.platform.hangman.repository.game.HangmanGameDao;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gamestats.GameStatsService;
import com.platform.hangman.service.rank.RankService;
import com.platform.hangman.service.userstats.UserStatsService;
import com.platform.hangman.util.GameStatus;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The unified hangman completion transaction (GAME-15). One {@code @Transactional} method locks
 * the game row, records the game stats, scores the player and writes the leaderboard entry, and
 * only then persists the completion ledger/outbox row — so an injected failure at any step rolls
 * the partial changes back, and the ledger's unique {@code game_id} makes a replay return the
 * existing completion instead of applying the deltas twice.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class GameCompletionServiceImpl implements GameCompletionService {

  /** The result string a won standalone game reports. Wire contract of the game rules. */
  static final String WIN_RESULT = "win";

  private final HangmanGameDao gameDao;

  private final HangmanGameService gameService;

  private final GameStatsService gameStatsService;

  private final UserStatsService userStatsService;

  private final RankService rankService;

  private final GameCompletionRepository completionRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Transactional
  @Override
  public GameCompletion completeGame(String gameId) {

    GameStatus status =
        WIN_RESULT.equals(gameService.getResultWord(gameId)) ? GameStatus.WON : GameStatus.LOST;
    return completeGame(gameId, status);
  }

  @Transactional
  @Override
  public GameCompletion completeGame(String gameId, GameStatus status) {

    // GAME-11/GAME-15: lock the game row first, so concurrent completions of the
    // same game serialize and only one of them records the deltas.
    HangmanGame game = gameDao.getForUpdate(gameId);
    if (game == null) {
      throw new EntityNotFoundException("Hangman game not found: " + gameId);
    }

    // Replay: the ledger already holds this game's completion, so return it
    // without touching stats or rank again.
    var existing = completionRepository.findByGameId(gameId);
    if (existing.isPresent()) {
      return existing.get();
    }

    HangmanGameStats gameStat = gameStatsService.updateGameStatsByStatus(gameId, status);
    UserStats stat = userStatsService.updateForGame(game);
    rankService.saveRank(stat, gameStat);

    // The ledger/outbox row is written last: if any step above failed, the
    // transaction rolls back and no completion is recorded.
    GameCompletion completion = new GameCompletion();
    completion.setGameId(gameId);
    completion.setStatus(status.name());
    completion.setScore(stat == null ? null : stat.getScore());
    completion.setCompletedAt(LocalDateTime.now());
    completion.setEventPayload(eventPayload(gameId, status, stat));
    completion.setPublished(false);
    return completionRepository.save(completion);
  }

  @Override
  public List<GameCompletion> findUnpublished() {

    return completionRepository.findByPublishedFalseOrderByCompletedAtAsc();
  }

  @Transactional
  @Override
  public void markPublished(String completionId) {

    GameCompletion completion =
        completionRepository
            .findById(completionId)
            .orElseThrow(
                () -> new EntityNotFoundException("Game completion not found: " + completionId));
    completion.setPublished(true);
  }

  // Local, single-threaded payload map (CI-04 PMD UseConcurrentHashMap
  // false positive).
  @SuppressWarnings("PMD.UseConcurrentHashMap")
  private String eventPayload(String gameId, GameStatus status, UserStats stat) {

    Map<String, Object> event = new LinkedHashMap<>();
    event.put("type", "GAME_COMPLETED");
    event.put("gameId", gameId);
    event.put("status", status.name());
    event.put("score", stat == null ? null : stat.getScore());
    event.put("completedAt", LocalDateTime.now().toString());
    try {
      return objectMapper.writeValueAsString(event);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Could not serialize the completion event", e);
    }
  }
}
