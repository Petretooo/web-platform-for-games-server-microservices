package tictactoe.api;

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
import tictactoe.dto.TicTacToeGameResponse;
import tictactoe.model.TicTacToeGame;
import tictactoe.service.game.TicTacToeGameService;

/**
 * The REST surface over the standalone tic-tac-toe games: a game is created, listed and read by
 * its id. The handlers stay thin — the game service performs all the game logic.
 */
@Validated
@RestController
@RequestMapping("/api/v1/games/tictactoe")
public class TicTacToeGameApi {

  /**
   * The service managing the tic-tac-toe games.
   */
  private final TicTacToeGameService gameService;

  /**
   * Constructs the controller over the game service.
   *
   * @param gameService the service managing the tic-tac-toe games
   */
  public TicTacToeGameApi(TicTacToeGameService gameService) {

    this.gameService = gameService;
  }

  /**
   * Returns one game by its id.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   */
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse> getGame(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(TicTacToeGameResponse.from(gameService.getGame(gameId)));
  }

  /**
   * Creates a new empty game.
   *
   * @return the id of the created game
   */
  @PostMapping
  public ResponseEntity<String> createGame() {

    TicTacToeGame game = gameService.createGame();
    String gameId = game.getId();

    ResponseEntity<String> created = new ResponseEntity<>(gameId, HttpStatus.CREATED);
    return created;
  }

  /**
   * Returns every game.
   *
   * @return the list of all games
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<TicTacToeGameResponse>> getRunningGames() {

    List<TicTacToeGameResponse> games =
        gameService.getAllGames().stream().map(TicTacToeGameResponse::from).toList();
    return ResponseEntity.ok(games);
  }
}
