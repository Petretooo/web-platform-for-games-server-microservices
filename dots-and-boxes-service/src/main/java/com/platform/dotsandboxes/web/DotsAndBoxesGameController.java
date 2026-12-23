package com.platform.dotsandboxes.web;

import com.platform.common.api.PageSlice;
import com.platform.dotsandboxes.dto.GameResponse;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.service.game.GameService;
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
 * The REST surface over the standalone dots-and-boxes games, {@code /api/v1/dots-and-boxes/games}:
 * a game is created, listed and read by its id. The handlers stay thin — the game service
 * performs all the game logic.
 */
@Validated
@RestController
@RequestMapping(DotsAndBoxesGameController.GAMES_BASE_PATH)
@Tag(name = "Dots and Boxes Games", description = "Standalone dots-and-boxes games")
public class DotsAndBoxesGameController {

  /**
   * The base path every standalone dots-and-boxes endpoint lives under.
   */
  static final String GAMES_BASE_PATH = "/api/v1/dots-and-boxes/games";

  /**
   * The service managing the dots-and-boxes games.
   */
  private final GameService gameService;

  /**
   * Constructs the controller over the game service.
   *
   * @param gameService the service managing the dots-and-boxes games
   */
  public DotsAndBoxesGameController(GameService gameService) {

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
  public ResponseEntity<List<GameResponse>> listGames(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<GameResponse> games =
        PageSlice.slice(
            this.gameService.getAllGames().stream().map(GameResponse::from).toList(), page, size);
    return ResponseEntity.ok(games);
  }

  /**
   * Creates one game with a fresh board.
   *
   * @return the 201 response carrying the id of the created game
   */
  @Operation(summary = "Creates one game with a fresh board")
  @PostMapping
  public ResponseEntity<String> createGame() {

    Game game = this.gameService.createGame();

    return ResponseEntity.created(URI.create(GAMES_BASE_PATH + "/" + game.getId()))
        .body(game.getId());
  }

  /**
   * Reads one game by its id.
   *
   * @param gameId the id of the game to read
   * @return the game with the given id
   */
  @Operation(summary = "Reads one game by its id")
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse> getGame(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(GameResponse.from(this.gameService.getGame(gameId)));
  }
}
