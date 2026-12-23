package com.platform.tictactoe.web;

import com.platform.common.api.PageSlice;
import com.platform.tictactoe.dto.TicTacToeGameResponse;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.service.game.TicTacToeGameService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the standalone tic-tac-toe games, {@code /api/v1/tictactoe/games}: a game
 * is created, listed and read by its id. The handlers stay thin — the game service performs all
 * the game logic.
 */
@Validated
@RestController
@RequestMapping(TicTacToeGameController.GAMES_BASE_PATH)
@Tag(name = "Tic-Tac-Toe Games", description = "Standalone tic-tac-toe games")
public class TicTacToeGameController {

  /**
   * The base path every standalone tic-tac-toe endpoint lives under.
   */
  static final String GAMES_BASE_PATH = "/api/v1/tictactoe/games";

  /**
   * The service managing the tic-tac-toe games.
   */
  private final TicTacToeGameService gameService;

  /**
   * Constructs the controller over the game service.
   *
   * @param gameService the service managing the tic-tac-toe games
   */
  public TicTacToeGameController(TicTacToeGameService gameService) {

    this.gameService = gameService;
  }

  /**
   * Returns one bounded page of games.
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the games of the requested page
   */
  @Operation(summary = "Returns one bounded page of games")
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<TicTacToeGameResponse>> listGames(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<TicTacToeGameResponse> games =
        PageSlice.slice(
            gameService.getAllGames().stream().map(TicTacToeGameResponse::from).toList(),
            page,
            size);
    return ResponseEntity.ok(games);
  }

  /**
   * Creates a new empty game.
   *
   * @return the 201 response carrying the id of the created game
   */
  @Operation(summary = "Creates a new empty game")
  @PostMapping
  public ResponseEntity<String> createGame() {

    TicTacToeGame game = gameService.createGame();
    String gameId = game.getId();

    return ResponseEntity.created(URI.create(GAMES_BASE_PATH + "/" + gameId)).body(gameId);
  }

  /**
   * Returns one game by its id.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   */
  @Operation(summary = "Returns one game by its id")
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse> getGame(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(TicTacToeGameResponse.from(gameService.getGame(gameId)));
  }
}
