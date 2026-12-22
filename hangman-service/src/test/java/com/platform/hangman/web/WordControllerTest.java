package com.platform.hangman.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.dto.CreateWordCommand;
import com.platform.hangman.dto.WordResponse;
import com.platform.hangman.model.Word;
import com.platform.hangman.service.word.WordService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link WordController}: the list handler reports the page count, the delete
 * handler answers no-content and the create handler answers created.
 */
class WordControllerTest {

  private static final int PAGE = 1;

  private static final String FIRST_WORD_ID = "first-word-id";

  private static final String SECOND_WORD_ID = "second-word-id";

  private static final String WORD_NAME = "hangman";

  private static final int LEVEL = 2;

  private static final long PAGE_COUNT = 3L;

  private static final int EXPECTED_WORDS = 2;

  private static final String SELF_LINK_REL = "self";

  @Mock private WordService wordService;

  private WordController controller;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    controller = new WordController(wordService);
  }

  @Test
  void shouldGetPageAsResponseDtosWithPageCount() {

    Word firstWord = new Word();
    firstWord.setWordId(FIRST_WORD_ID);

    Word secondWord = new Word();
    secondWord.setWordId(SECOND_WORD_ID);

    when(wordService.findByPage(PAGE, 20)).thenReturn(List.of(firstWord, secondWord));
    when(wordService.numberOfPages(20)).thenReturn(PAGE_COUNT);

    ResponseEntity<WordResponse.WordPageResponse> response = controller.listWords(PAGE, 20);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    WordResponse.WordPageResponse body = response.getBody();
    assertNotNull(body);
    assertEquals(PAGE_COUNT, body.pageCount());
    assertEquals(EXPECTED_WORDS, body.words().size());
    assertEquals(FIRST_WORD_ID, body.words().get(0).wordId());
  }

  @Test
  void shouldDeleteWord() {

    ResponseEntity<Void> response = controller.deleteWord(WORD_NAME);

    verify(wordService).deleteWord(WORD_NAME);
    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
  }

  @Test
  void shouldCreateWord() {

    Word word = new Word();
    word.setWordName(WORD_NAME);
    word.setLevelDifficulty(LEVEL);
    when(wordService.saveWord(WORD_NAME, LEVEL)).thenReturn(word);

    ResponseEntity<WordResponse> response =
        controller.createWord(new CreateWordCommand(WORD_NAME, LEVEL));

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(WORD_NAME, response.getBody().wordName());
    assertEquals(LEVEL, response.getBody().levelDifficulty());
  }
}
