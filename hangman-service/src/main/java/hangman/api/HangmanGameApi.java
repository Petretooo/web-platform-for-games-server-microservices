package hangman.api;

import hangman.client.UserServiceClient;
import hangman.dto.HangmanGameResponse;
import hangman.dto.User;
import hangman.kafka.GameRecordProducerService;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameStats;
import hangman.model.UserStats;
import hangman.service.game.HangmanGameService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.rank.RankService;
import hangman.service.userstats.UserStatsService;
import hangman.util.GameMode;
import hangman.util.UserServiceException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import platform.common.api.PageSlice;

/**
 * The REST surface over the standalone hangman games: a game is created for a user, read by its id,
 * tried letter by letter and the running games are listed. The handlers stay thin — the game,
 * stats, rank and user-stats services perform all the game logic.
 *
 * <p>Creation publishes the game-stats record only on success (GAME-08); a missing user
 * returns 404 and publishes nothing. Every other endpoint had its record publishing commented
 * out in the source and stays without one.
 */
@Validated
@RestController
@RequestMapping("/api/v1/games/hangman")
@RequiredArgsConstructor
public class HangmanGameApi {

  /**
   * The base path every standalone hangman endpoint lives under. Wire contract: must not change.
   */
  static final String ENDPOINT = "/api/v1/games/hangman/";

  /**
   * The endpoint recorded when a game is created. Wire contract: must not change — the stats
   * record keeps this exact (double-slashed) endpoint string.
   */
  static final String CREATE_GAME_ENDPOINT = ENDPOINT + "/create/{username}";

  /**
   * The service managing the standalone hangman games.
   */
  private final HangmanGameService gameService;

  /**
   * The service updating the per-user stats.
   */
  private final UserStatsService userStatsService;

  /**
   * The template used to resolve users by username.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The service managing the game stats.
   */
  private final GameStatsService gameStatsService;

  /**
   * The service managing the leaderboard.
   */
  private final RankService rankService;

  /**
   * The producer publishing the game-stats records.
   */
  private final GameRecordProducerService gameRecordProducerService;

  /**
   * Constructs the controller over the game, user-stats, stats and rank services.
   *
   * @param gameService the service managing the standalone hangman games
   * @param userStatsService the service updating the per-user stats
   * @param restTemplate the template used to resolve users by username
   * @param gameStatsService the service managing the game stats
   * @param rankService the service managing the leaderboard
   * @param gameRecordProducerService the producer publishing the game-stats records
   */

  /**
   * Returns one game by its id with a self-link attached.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   */
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<HangmanGameResponse> getGame(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(HangmanGameResponse.from(gameService.getGame(gameId)));
  }

  /**
   * Enters one letter into the game; when the word is finished the game stats, the user stats and
   * the leaderboard entry are updated.
   *
   * @param gameId the id of the game to try on
   * @param letter the letter entered into the game
   */
  @PutMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public void makeTry(
      @PathVariable @NotBlank @Size(max = 100) String gameId,
      @RequestParam("letter") @NotBlank @Size(max = 1) String letter) {

    HangmanGame game = gameService.getGame(gameId);
    gameService.enterCharacter(gameId, letter);

    boolean wordFinished = gameService.resultWord(gameId) != null;
    if (wordFinished) {
      HangmanGameStats gameStat = gameStatsService.updateGameStats(gameId);
      UserStats stat = userStatsService.update(game);
      rankService.saveRank(stat, gameStat);
    }
  }

  /**
   * Creates a game for the user with the given username. The user is resolved through the user
   * service; when the lookup fails a {@link UserServiceException} is raised.
   *
   * <p>The game-stats record is published only when the user exists and the game was created
   * (GAME-08); a missing user returns 404 and publishes nothing.
   *
   * @param username the username of the player the game is created for
   * @return the id of the created game, or 404 when the user could not be resolved
   */
  @PostMapping(value = "/create/{username}")
  public ResponseEntity<String> createGame(
      @PathVariable @NotBlank @Size(max = 20) String username) {

    User user = fetchUserByName(username);

    if (user != null) {
      HangmanGame game = gameService.createGame(user);
      userStatsService.save(user, game.getCurrentWord());
      gameStatsService.saveGameStats(game);
      // GAME-08: the creation event is published only for a successfully
      // created game, inside the success flow.
      gameRecordProducerService.sendGameRecord(CREATE_GAME_ENDPOINT, GameMode.SINGLEPLAYER);
      return ResponseEntity.created(URI.create(ENDPOINT + game.getId())).body(game.getId());
    }

    // GAME-08: a missing user is a controlled 404, not a null response,
    // and no success event is published for a game that was not created.
    return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
  }

  /**
   * Returns every running game, each with a self-link attached.
   *
   * @return the list of running games
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<HangmanGameResponse>> getRunningGames(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<HangmanGameResponse> games =
        PageSlice.slice(
            gameService.getRunningGame().stream().map(HangmanGameResponse::from).toList(),
            page,
            size);
    return ResponseEntity.ok(games);
  }

  /**
   * Returns the letters already used in one game.
   *
   * @param gameId the id of the game to read the used letters of
   * @return the letters used in the game
   */
  @GetMapping(value = "/letters/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> getGameUsedLetters(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    List<String> letters = gameService.getusedLettersArray(gameId);

    return ResponseEntity.ok(letters);
  }

  private User fetchUserByName(String username) {
    try {
      return userServiceClient.findByUsername(username);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
    }
  }
}
