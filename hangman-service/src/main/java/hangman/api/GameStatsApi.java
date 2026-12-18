package hangman.api;

import hangman.model.HangmanGameStats;
import hangman.service.gamestats.GameStatsService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the hangman game stats: the stats recorded for one game. The handler stays
 * thin — the game stats service performs all the logic.
 */
@RestController
@RequestMapping("/api/v1/game/stats")
public class GameStatsApi {

  /**
   * The service managing the game stats.
   */
  private final GameStatsService gameStatsService;

  /**
   * Constructs the controller over the game stats service.
   *
   * @param gameStatsService the service managing the game stats
   */
  public GameStatsApi(GameStatsService gameStatsService) {
    this.gameStatsService = gameStatsService;
  }

  /**
   * Returns the stats recorded for one game.
   *
   * @param gameId the id of the game to read the stats of
   * @return the stats of the game
   */
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<HangmanGameStats> getGameStats(@PathVariable String gameId) {

    HangmanGameStats gameStats = this.gameStatsService.getGameStats(gameId);
    return ResponseEntity.ok(gameStats);
  }
}
