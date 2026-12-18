package hangman.api;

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
import java.util.List;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

/**
 * The REST surface over the standalone hangman games: a game is created for a user, read by its id,
 * tried letter by letter and the running games are listed. The handlers stay thin — the game,
 * stats, rank and user-stats services perform all the game logic.
 *
 * <p>Known quirk (preserved on purpose): {@link #createGame(String)} publishes the game-stats
 * record only in the branch where the user could NOT be resolved (and returns {@code null} then),
 * the opposite of what the name suggests; every other endpoint had its record publishing commented
 * out in the source and stays without one. Fixing either would change the stats records, so both
 * are reported instead.
 */
@RestController
@RequestMapping("/api/v1/games/hangman")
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
   * The user-service URL resolving a player by username. Hardcoded service URL kept
   * byte-identical (reported).
   */
  static final String USER_SERVICE_URL = "http://user-service/api/v1/users/{username}";

  /**
   * The self-link template added to every game returned by this controller. Hardcoded localhost
   * URL with a path that does not match the controller mapping; kept byte-identical (reported).
   */
  static final String URL_GAME_SELF_REF = "http://localhost:8080/hangman/api/v1/games/%s";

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
  private final RestTemplate restTemplate;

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
  public HangmanGameApi(
      HangmanGameService gameService,
      UserStatsService userStatsService,
      RestTemplate restTemplate,
      GameStatsService gameStatsService,
      RankService rankService,
      GameRecordProducerService gameRecordProducerService) {

    this.gameService = gameService;
    this.userStatsService = userStatsService;
    this.restTemplate = restTemplate;
    this.gameStatsService = gameStatsService;
    this.rankService = rankService;
    this.gameRecordProducerService = gameRecordProducerService;
  }

  /**
   * Returns one game by its id with a self-link attached.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   */
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<HangmanGame> getGame(@PathVariable String gameId) {

    HangmanGame game = gameService.getGame(gameId);
    Link link = Link.of(String.format(URL_GAME_SELF_REF, gameId)).withSelfRel();
    game.add(link);

    return ResponseEntity.ok(game);
  }

  /**
   * Enters one letter into the game; when the word is finished the game stats, the user stats and
   * the leaderboard entry are updated.
   *
   * @param gameId the id of the game to try on
   * @param letter the letter entered into the game
   */
  @PutMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public void makeTry(@PathVariable String gameId, @RequestParam("letter") String letter) {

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
   * <p>Known quirk (preserved on purpose): the game-stats record is published only when the user
   * could NOT be resolved (the method returns {@code null} in that branch), and the stats/user
   * records are saved only when the user exists. The inverted-looking flow is the real behavior
   * and is kept byte-identical (reported).
   *
   * @param username the username of the player the game is created for
   * @return the id of the created game, or {@code null} when the user could not be resolved
   */
  @PostMapping(value = "/create/{username}")
  public ResponseEntity<String> createGame(@PathVariable String username) {

    User user = fetchUserByName(username);

    if (user != null) {
      HangmanGame game = gameService.createGame(user);
      userStatsService.save(user, game.getCurrentWord());
      gameStatsService.saveGameStats(game);
      return new ResponseEntity<>(game.getId(), HttpStatus.CREATED);
    }

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ENDPOINT, GameMode.SINGLEPLAYER);
    return null;
  }

  /**
   * Returns every running game, each with a self-link attached.
   *
   * @return the list of running games
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<HangmanGame>> getRunningGames() {

    List<HangmanGame> games = gameService.getRunningGame();
    games.forEach(
        game -> game.add(Link.of(String.format(URL_GAME_SELF_REF, game.getId())).withSelfRel()));

    return ResponseEntity.ok(games);
  }

  /**
   * Returns the letters already used in one game.
   *
   * @param gameId the id of the game to read the used letters of
   * @return the letters used in the game
   */
  @GetMapping(value = "/letters/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> getGameUsedLetters(@PathVariable String gameId) {

    List<String> letters = gameService.getusedLettersArray(gameId);

    return ResponseEntity.ok(letters);
  }

  private User fetchUserByName(String username) {
    try {
      return restTemplate.getForObject(USER_SERVICE_URL, User.class, username);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
    }
  }
}
