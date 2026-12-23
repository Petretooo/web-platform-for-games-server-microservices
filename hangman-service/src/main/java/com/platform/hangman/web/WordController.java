package com.platform.hangman.web;

import com.platform.common.api.PageSlice;
import com.platform.hangman.dto.CreateWordCommand;
import com.platform.hangman.dto.WordResponse;
import com.platform.hangman.model.Word;
import com.platform.hangman.service.word.WordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the hangman word pool, {@code /api/v1/hangman/words}: pages of words are
 * listed, words are created and deleted. The handler stays thin — the word service performs all
 * the logic.
 */
@Validated
@RestController
@RequestMapping(WordController.WORDS_BASE_PATH)
@Tag(name = "Hangman Words", description = "Hangman word pool")
public class WordController {

  /**
   * Base path of the word pool collection.
   */
  static final String WORDS_BASE_PATH = "/api/v1/hangman/words";

  /**
   * The service managing the word pool.
   */
  private final WordService wordService;

  /**
   * Constructs the controller over the word service.
   *
   * @param wordService the service managing the word pool
   */
  public WordController(WordService wordService) {
    this.wordService = wordService;
  }

  /**
   * Returns one page of the word pool, each word with a self-link attached, plus the total number
   * of pages.
   *
   * @param page the 1-based number of the page to load
   * @param size the number of words per page
   * @return the words of the page and the page count
   */
  @Operation(
      summary =
          "Returns one page of the word pool, each word with a self-link attached, plus the total number")
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<WordResponse.WordPageResponse> listWords(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<WordResponse> words =
        wordService.findByPage(page, size).stream().map(WordResponse::from).toList();
    return ResponseEntity.ok(
        new WordResponse.WordPageResponse(words, wordService.numberOfPages(size)));
  }

  /**
   * Deletes one word from the pool by its name.
   *
   * @param wordName the name of the word to delete
   * @return an empty no-content response
   */
  @Operation(summary = "Deletes one word from the pool by its name")
  @DeleteMapping(value = "/{wordName}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteWord(
      @PathVariable("wordName") @NotBlank @Size(max = 100) String wordName) {

    wordService.deleteWord(wordName);
    return ResponseEntity.noContent().build();
  }

  /**
   * Creates one word in the pool.
   *
   * @param command the word name and difficulty level to create
   * @return the 201 response carrying the created word
   */
  @Operation(summary = "Creates one word in the pool")
  @PostMapping
  public ResponseEntity<WordResponse> createWord(@Valid @RequestBody CreateWordCommand command) {

    Word word = wordService.saveWord(command.wordName(), command.level());
    return ResponseEntity.created(URI.create(WORDS_BASE_PATH + "/" + word.getWordName()))
        .body(WordResponse.from(word));
  }
}
