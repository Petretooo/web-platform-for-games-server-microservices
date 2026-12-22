package hangman.api;

import hangman.dto.WordResponse;
import hangman.model.Word;
import hangman.service.word.WordService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the hangman word pool: pages of words are listed, words are created and
 * deleted. The handler stays thin — the word service performs all the logic.
 */
@Validated
@RestController
@RequestMapping("/api/v1/words")
public class WordApi {

  /**
   * The service managing the word pool.
   */
  private final WordService wordService;

  /**
   * Constructs the controller over the word service.
   *
   * @param wordService the service managing the word pool
   */
  public WordApi(WordService wordService) {
    this.wordService = wordService;
  }

  /**
   * Returns one page of the word pool, each word with a self-link attached, plus the total number
   * of pages.
   *
   * @param page the 1-based number of the page to load
   * @return the words of the page and the page count
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<WordResponse.WordPageResponse> getPage(@RequestParam @Min(1) int page) {

    List<WordResponse> words =
        wordService.findByPage(page).stream().map(WordResponse::from).toList();
    return ResponseEntity.ok(new WordResponse.WordPageResponse(words, wordService.numberPages()));
  }

  /**
   * Deletes one word from the pool by its name.
   *
   * @param word the name of the word to delete
   * @return an empty no-content response
   */
  @DeleteMapping(value = "/{word}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<WordResponse> deleteWord(
      @PathVariable("word") @NotBlank @Size(max = 100) String word) {

    wordService.deleteWord(word);
    return ResponseEntity.noContent().build();
  }

  /**
   * Creates one word in the pool.
   *
   * @param page the page the word is attached to (unused by the service)
   * @param wordName the name of the word to create
   * @param level the difficulty level of the word
   * @return the created word
   */
  @PostMapping
  public ResponseEntity<WordResponse> createWord(
      @RequestParam @Min(1) int page,
      @RequestParam @NotBlank @Size(max = 100) String wordName,
      @RequestParam @Min(1) int level) {

    Word word = wordService.saveWord(wordName, level);
    return ResponseEntity.created(URI.create("/api/v1/words/" + word.getWordName()))
        .body(WordResponse.from(word));
  }
}
