package hangman.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import hangman.service.game.HangmanGameService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link AlphabetApi}: the handler hands the unused characters of the game service
 * straight back as the response body.
 */
class AlphabetApiTest {

  private static final String GAME_ID = "game-id";

  private static final char FIRST_LETTER = 'a';

  private static final char SECOND_LETTER = 'b';

  private static final int EXPECTED_LETTERS = 2;

  @Mock private HangmanGameService hangmanGameService;

  private AlphabetApi alphabetApi;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    alphabetApi = new AlphabetApi(hangmanGameService);
  }

  @Test
  void shouldGetAlphabet() {

    List<Character> characters = List.of(FIRST_LETTER, SECOND_LETTER);
    when(hangmanGameService.getUnusedCharacters(GAME_ID)).thenReturn(characters);

    ResponseEntity<List<Character>> response = alphabetApi.getAlphabet(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(EXPECTED_LETTERS, response.getBody().size());
    assertEquals(characters, response.getBody());
  }
}
