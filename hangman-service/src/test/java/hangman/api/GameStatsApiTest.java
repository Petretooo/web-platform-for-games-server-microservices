package hangman.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import hangman.dto.HangmanGameResponse;
import hangman.model.HangmanGameStats;
import hangman.service.gamestats.GameStatsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link GameStatsApi}: the handler hands the stats of the game stats service
 * straight back as the response body.
 */
class GameStatsApiTest {

  private static final String GAME_ID = "game-id";

  @Mock private GameStatsService gameStatsService;

  private GameStatsApi gameStatsApi;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    gameStatsApi = new GameStatsApi(gameStatsService);
  }

  @Test
  void shouldGetGameStats() {

    HangmanGameStats gameStats = new HangmanGameStats();
    gameStats.setGameId(GAME_ID);
    when(gameStatsService.getGameStats(GAME_ID)).thenReturn(gameStats);

    ResponseEntity<HangmanGameResponse.HangmanGameStatsResponse> response =
        gameStatsApi.getGameStats(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(GAME_ID, response.getBody().gameId());
  }
}
