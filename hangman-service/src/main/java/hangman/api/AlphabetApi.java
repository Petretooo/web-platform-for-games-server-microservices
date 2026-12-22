package hangman.api;

import hangman.service.game.HangmanGameService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the hangman alphabet: the letters a player has not tried yet in one game.
 * The handler stays thin — the game service performs all the game logic.
 */
@Validated
@RestController
@RequestMapping("/api/v1/alphabet")
public class AlphabetApi {

  /**
   * The service managing the standalone hangman games.
   */
  private final HangmanGameService hangmanGameService;

  /**
   * Constructs the controller over the game service.
   *
   * @param hangmanGameService the service managing the standalone hangman games
   */
  public AlphabetApi(HangmanGameService hangmanGameService) {
    this.hangmanGameService = hangmanGameService;
  }

  /**
   * Returns the letters the player has not tried yet in the given game.
   *
   * @param gameId the id of the game to read the alphabet of
   * @return the unused letters of the game
   */
  @GetMapping(value = "/{gameId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Character>> getAlphabet(
      @PathVariable @NotBlank @Size(max = 100) String gameId) {

    return ResponseEntity.ok(hangmanGameService.getUnusedCharacters(gameId));
  }
}
