package hangman.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hangman.dto.WordDto;
import hangman.model.Word;
import hangman.service.word.WordService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link WordApi}: the page handler attaches the self-link to every word and reports
 * the page count, the delete handler answers no-content and the create handler answers created.
 */
class WordApiTest {

  private static final int PAGE = 1;

  private static final String FIRST_WORD_ID = "first-word-id";

  private static final String SECOND_WORD_ID = "second-word-id";

  private static final String WORD_NAME = "hangman";

  private static final int LEVEL = 2;

  private static final long PAGE_COUNT = 3L;

  private static final int EXPECTED_WORDS = 2;

  private static final String SELF_LINK_REL = "self";

  @Mock private WordService wordService;

  private WordApi wordApi;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    wordApi = new WordApi(wordService);
  }

  @Test
  void shouldGetPageWithSelfLinksAndPageCount() {

    Word firstWord = new Word();
    firstWord.setWordId(FIRST_WORD_ID);

    Word secondWord = new Word();
    secondWord.setWordId(SECOND_WORD_ID);

    when(wordService.findByPage(PAGE)).thenReturn(List.of(firstWord, secondWord));
    when(wordService.numberPages()).thenReturn(PAGE_COUNT);

    ResponseEntity<WordDto> response = wordApi.getPage(PAGE);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    WordDto body = response.getBody();
    assertNotNull(body);
    assertEquals(PAGE_COUNT, body.getPageCount());
    assertEquals(EXPECTED_WORDS, body.getWords().size());

    String expectedFirstHref = String.format(WordApi.URL_WORD_SELF_REF, FIRST_WORD_ID);
    Optional<Link> firstSelfLink = firstWord.getLink(SELF_LINK_REL);
    assertTrue(firstSelfLink.isPresent());
    assertEquals(expectedFirstHref, firstSelfLink.get().getHref());

    String expectedSecondHref = String.format(WordApi.URL_WORD_SELF_REF, SECOND_WORD_ID);
    Optional<Link> secondSelfLink = secondWord.getLink(SELF_LINK_REL);
    assertTrue(secondSelfLink.isPresent());
    assertEquals(expectedSecondHref, secondSelfLink.get().getHref());
  }

  @Test
  void shouldDeleteWord() {

    ResponseEntity<Word> response = wordApi.deleteWord(WORD_NAME);

    verify(wordService).deleteWord(WORD_NAME);
    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
  }

  @Test
  void shouldCreateWord() {

    Word word = new Word();
    word.setWordName(WORD_NAME);
    word.setLevelDifficulty(LEVEL);
    when(wordService.saveWord(WORD_NAME, LEVEL)).thenReturn(word);

    ResponseEntity<Word> response = wordApi.createWord(PAGE, WORD_NAME, LEVEL);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(word, response.getBody());
  }
}
