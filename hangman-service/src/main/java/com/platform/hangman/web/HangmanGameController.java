package com.platform.hangman.web;

import com.platform.common.api.PageSlice;
import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.CreateHangmanGameCommand;
import com.platform.hangman.dto.HangmanGameResponse;
import com.platform.hangman.dto.SubmitMoveCommand;
import com.platform.hangman.dto.User;
import com.platform.hangman.kafka.GameRecordProducerService;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.service.completion.GameCompletionService;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gamestats.GameStatsService;
import com.platform.hangman.service.userstats.UserStatsService;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.UserServiceException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/**
 * The REST surface over the standalone hangman games, {@code /api/v1/hangman/games}: a game is
 * created for a user, read by its id, played letter by letter (moves, used letters, alphabet)
 * and its stats are read. The handlers stay thin — the game, stats, rank and user-stats services
 * perform all the game logic.
 *
 * <p>Creation publishes the game-stats record only on success (GAME-08); a missing user returns
 * 404 and publishes nothing.
 */
@Validated
@RestController
@RequestMapping(HangmanGameController.GAMES_BASE_PATH)
@RequiredArgsConstructor
@Tag(name = "Hangman Games", description = "Standalone hangman games")
public class HangmanGameController {

  /**
   * The base path every standalone hangman endpoint lives under.
   */
  static final String GAMES_BASE_PATH = "/api/v1/hangman/games";

  /**
   * The endpoint recorded when a game is created. Wire contract: must not change — the stats
   * record keeps this exact (double-slashed) endpoint string.
   */
  static final String CREATE_GAME_ENDPOINT = GAMES_BASE_PATH + "/create/{username}";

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
   * The service completing finished games atomically (GAME-15).
   */
  private final GameCompletionService gameCompletionService;

  /**
   * The producer publishing the game-stats records.
   */
  private final GameRecordProducerService gameRecordProducerService;

  /**
   * Returns one bounded page of running games.
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the games of the requested page
   */
  @Operation(summary = "Returns one bounded page of running games")
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<HangmanGameResponse>> listGames(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<HangmanGameResponse> games =
        PageSlice.slice(
            gameService.getRunningGames().stream().map(HangmanGameResponse::from).toList(),
            page,
            size);
    return ResponseEntity.ok(games);
  }

  /**
   * Creates a game for the player named in the command. The user is resolved through the user
   * service; a missing user returns 404 and publishes nothing (GAME-08).
   *
   * @param command the creation command naming the player
   * @return the 201 response carrying the id of the created game
   * @throws ResponseStatusException with 404 when no user matches the username
   */
  @Operation(
      summary =
          "Creates a game for the player named in the command. The user is resolved through the user")
  @PostMapping
  public ResponseEntity<String> createGame(@Valid @RequestBody CreateHangmanGameCommand command) {

    User user = loadUserByUsername(command.username());

    HangmanGame game = gameService.createGame(user);
    userStatsService.saveForUser(user, game.getCurrentWord());
    gameStatsService.saveGameStats(game);
    // GAME-08: the creation event is published only for a successfully
    // created game, inside the success flow.
    gameRecordProducerService.sendGameRecord(
        CREATE_GAME_ENDPOINT, GameMode.SINGLEPLAYER, game.getId());
    return ResponseEntity.created(URI.create(GAMES_BASE_PATH + "/" + game.getId()))
        .body(game.getId());
  }

  /**
   * Returns one game by its id.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   */
  @Operation(summary = "Returns one game by its id")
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
   * @param command the letter entered into the game
   * @return the 204 response
   */
  @Operation(
      summary =
          "Enters one letter into the game; when the word is finished the game stats, the user stats and")
  @PostMapping(value = "/{gameId}/moves", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> submitMove(
      @PathVariable @NotBlank @Size(max = 100) String gameId,
      @Valid @RequestBody SubmitMoveCommand command) {

    gameService.getGame(gameId);
    gameService.submitLetter(gameId, command.letter());

    // GAME-15: completion (game stats, user stats, rank and the completion
    // ledger/outbox row) runs in one transaction inside the completion
    // service, not as separate controller steps.
    if (gameService.getResultWord(gameId) != null) {
      gameCompletionService.completeGame(gameId);
    }
    return ResponseEntity.noContent().build();
  }

  /**
   * Returns the letters already used in one game.
   *
   * @param gameId the id of the game to read the used letters of
   * @return the letters used in the game
   */
  @Operation(summary = "Returns the letters already used in one game")
  @GetMapping(value = "/{gameId}/moves", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> listMoves(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(gameService.getUsedLetters(gameId));
  }

  /**
   * Returns the letters the player has not tried yet in the given game.
   *
   * @param gameId the id of the game to read the alphabet of
   * @return the unused letters of the game
   */
  @Operation(summary = "Returns the letters the player has not tried yet in the given game")
  @GetMapping(value = "/{gameId}/alphabet", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Character>> getAlphabet(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(gameService.getUnusedLetters(gameId));
  }

  /**
   * Returns the stats recorded for one game.
   *
   * @param gameId the id of the game to read the stats of
   * @return the stats of the game
   */
  @Operation(summary = "Returns the stats recorded for one game")
  @GetMapping(value = "/{gameId}/stats", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<HangmanGameResponse.HangmanGameStatsResponse> getGameStats(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    HangmanGameStats gameStats = gameStatsService.getGameStats(gameId);
    return ResponseEntity.ok(
        new HangmanGameResponse.HangmanGameStatsResponse(
            gameStats.getId(),
            gameStats.isWordFound(),
            gameStats.getWrongTries(),
            gameStats.getGameStart(),
            gameStats.getGameEnd(),
            gameStats.getGameResult(),
            gameStats.getGameId()));
  }

  private User loadUserByUsername(String username) {
    try {
      return userServiceClient.findByUsername(username);
    } catch (HttpStatusCodeException exception) {
      if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND, "User not found: " + username, exception);
      }
      throw new UserServiceException(exception.getMessage(), exception);
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
  }
}
