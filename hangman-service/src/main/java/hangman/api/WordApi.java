package hangman.api;

import hangman.dto.WordDto;
import hangman.model.Word;
import hangman.service.word.WordService;
import java.util.List;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
@RestController
@RequestMapping("/api/v1/words")
public class WordApi {

  /**
   * The self-link template added to every word of a page. Hardcoded localhost URL kept
   * byte-identical (reported).
   */
  static final String URL_WORD_SELF_REF = "http://localhost:8080/hangman/api/v1/words/%s";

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
  public ResponseEntity<WordDto> getPage(@RequestParam int page) {

    List<Word> words = wordService.findByPage(page);
    words.forEach(
        word ->
            word.add(Link.of(String.format(URL_WORD_SELF_REF, word.getWordId())).withSelfRel()));

    WordDto bean = new WordDto();
    bean.setPageCount(wordService.numberPages());
    bean.setWords(words);
    return ResponseEntity.ok(bean);
  }

  /**
   * Deletes one word from the pool by its name.
   *
   * @param word the name of the word to delete
   * @return an empty no-content response
   */
  @DeleteMapping(value = "/{word}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Word> deleteWord(@PathVariable("word") String word) {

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
  public ResponseEntity<Word> createWord(
      @RequestParam int page, @RequestParam String wordName, @RequestParam int level) {

    Word word = wordService.saveWord(wordName, level);
    return new ResponseEntity<>(word, HttpStatus.CREATED);
  }
}
