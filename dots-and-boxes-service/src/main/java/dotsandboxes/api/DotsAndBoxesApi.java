package dotsandboxes.api;

import dotsandboxes.dto.GameResponse;
import dotsandboxes.model.Game;
import dotsandboxes.service.game.GameService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the standalone dots-and-boxes games: a game is created, listed and read
 * by its id. The handlers stay thin — the game service performs all the game logic.
 */
@Validated
@RestController
@RequestMapping("/api/v1/games/dotsandboxes")
public class DotsAndBoxesApi {

  /**
   * The service managing the dots-and-boxes games.
   */
  private final GameService gameService;

  /**
   * Constructs the controller over the game service.
   *
   * @param gameService the service managing the dots-and-boxes games
   */
  public DotsAndBoxesApi(GameService gameService) {

    this.gameService = gameService;
  }

  /**
   * Reads one game by its id.
   *
   * @param gameId the id of the game to read
   * @return the game with the given id
   */
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse> getGame(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(GameResponse.from(this.gameService.getGame(gameId)));
  }

  /**
   * Creates one game with a fresh board.
   *
   * @return the id of the created game
   */
  @PostMapping
  public ResponseEntity<String> createGame() {

    Game game = this.gameService.createGame();

    return new ResponseEntity<>(game.getId(), HttpStatus.CREATED);
  }

  /**
   * Reads every stored game.
   *
   * @return all games
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<GameResponse>> getRunningGames() {

    List<GameResponse> games =
        this.gameService.getAllGames().stream().map(GameResponse::from).toList();
    return ResponseEntity.ok(games);
  }
}
