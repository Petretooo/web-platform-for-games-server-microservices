package com.platform.hangman.service.completion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * GAME-15: the unified completion transaction. A first completion records game stats, user stats
 * and rank and persists the ledger/outbox row; a replay returns the existing completion without
 * re-applying the deltas; an injected failure before the ledger write leaves no completion
 * recorded (the transaction rolls the partial changes back).
 */
class GameCompletionServiceImplTest {

  private static final String GAME_ID = "game-id";

  @Mock private HangmanGameDao gameDao;

  @Mock private HangmanGameService gameService;

  @Mock private GameStatsService gameStatsService;

  @Mock private UserStatsService userStatsService;

  @Mock private RankService rankService;

  @Mock private GameCompletionRepository completionRepository;

  @InjectMocks private GameCompletionServiceImpl completionService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldRecordStatsRankAndLedgerOnFirstCompletion() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    HangmanGameStats gameStat = new HangmanGameStats();
    UserStats stat = new UserStats();
    stat.setScore(425);
    GameCompletion saved = new GameCompletion();
    saved.setGameId(GAME_ID);

    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);
    when(completionRepository.findByGameId(GAME_ID)).thenReturn(Optional.empty());
    when(gameStatsService.updateGameStatsByStatus(GAME_ID, GameStatus.WON)).thenReturn(gameStat);
    when(userStatsService.updateForGame(game)).thenReturn(stat);
    when(completionRepository.save(any(GameCompletion.class))).thenReturn(saved);

    GameCompletion completion = completionService.completeGame(GAME_ID, GameStatus.WON);

    assertEquals(saved, completion);
    verify(gameStatsService).updateGameStatsByStatus(GAME_ID, GameStatus.WON);
    verify(userStatsService).updateForGame(game);
    verify(rankService).saveRank(stat, gameStat);
    verify(completionRepository).save(any(GameCompletion.class));
  }

  @Test
  void shouldDeriveWonFromResultWordForStandaloneCompletion() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    when(gameService.getResultWord(GAME_ID)).thenReturn("win");
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);
    when(completionRepository.findByGameId(GAME_ID)).thenReturn(Optional.empty());
    when(gameStatsService.updateGameStatsByStatus(GAME_ID, GameStatus.WON))
        .thenReturn(new HangmanGameStats());
    when(userStatsService.updateForGame(game)).thenReturn(null);
    when(completionRepository.save(any(GameCompletion.class))).thenReturn(new GameCompletion());

    completionService.completeGame(GAME_ID);

    verify(gameStatsService).updateGameStatsByStatus(GAME_ID, GameStatus.WON);
    verify(rankService).saveRank(isNull(), any(HangmanGameStats.class));
  }

  @Test
  void shouldReturnExistingCompletionOnReplayWithoutReapplyingDeltas() {

    GameCompletion existing = new GameCompletion();
    existing.setGameId(GAME_ID);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(new HangmanGame());
    when(completionRepository.findByGameId(GAME_ID)).thenReturn(Optional.of(existing));

    GameCompletion completion = completionService.completeGame(GAME_ID, GameStatus.LOST);

    assertEquals(existing, completion);
    verify(gameStatsService, never()).updateGameStatsByStatus(anyString(), any());
    verify(userStatsService, never()).updateForGame(any());
    verify(rankService, never()).saveRank(any(), any());
    verify(completionRepository, never()).save(any());
  }

  @Test
  void shouldNotRecordLedgerWhenRankStepFails() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);
    when(completionRepository.findByGameId(GAME_ID)).thenReturn(Optional.empty());
    when(gameStatsService.updateGameStatsByStatus(GAME_ID, GameStatus.WON))
        .thenReturn(new HangmanGameStats());
    when(userStatsService.updateForGame(game)).thenReturn(new UserStats());
    org.mockito.Mockito.doThrow(new IllegalStateException("rank store down"))
        .when(rankService)
        .saveRank(any(), any());

    assertThrows(
        IllegalStateException.class, () -> completionService.completeGame(GAME_ID, GameStatus.WON));

    // The ledger is written last, so the injected failure leaves no completion
    // recorded; the surrounding transaction rolls the stat deltas back too.
    verify(completionRepository, never()).save(any());
  }

  @Test
  void shouldStillRecordLedgerWhenNoScoreWasEarned() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);
    when(completionRepository.findByGameId(GAME_ID)).thenReturn(Optional.empty());
    when(gameStatsService.updateGameStatsByStatus(GAME_ID, GameStatus.DRAW))
        .thenReturn(new HangmanGameStats());
    when(userStatsService.updateForGame(game)).thenReturn(null);
    when(completionRepository.save(any(GameCompletion.class)))
        .thenAnswer(invocation -> {
          GameCompletion completion = invocation.getArgument(0);
          assertEquals(GAME_ID, completion.getGameId());
          assertEquals("DRAW", completion.getStatus());
          assertFalse(completion.isPublished());
          assertNotNull(completion.getEventPayload());
          return completion;
        });

    completionService.completeGame(GAME_ID, GameStatus.DRAW);

    verify(rankService).saveRank(isNull(), any(HangmanGameStats.class));
    verify(completionRepository).save(any(GameCompletion.class));
  }
}
