package hangman.service.word;

import hangman.model.Word;
import hangman.repository.word.WordDao;
import java.util.List;
import java.util.Random;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The hangman word pool: the words are read page by page for the wire, one random word is drawn
 * for every new game, and words are created and removed by their name.
 */
@Service
@Transactional
public class WordServiceImpl implements WordService {

  /**
   * The number of words every page of the pool carries. Wire contract of the pagination: must not
   * change.
   */
  static final int PAGE_SIZE = 10;

  /**
   * The property the words of a page are ordered by. Wire contract: must not change.
   */
  static final String WORD_NAME_PROPERTY = "wordName";

  /**
   * The data-access object persisting and reading the words.
   */
  private final WordDao wordDao;

  /**
   * Constructs the service over the word DAO.
   *
   * @param wordDao the data-access object persisting and reading the words
   */
  public WordServiceImpl(WordDao wordDao) {

    this.wordDao = wordDao;
  }

  @Override
  public Word randomWordGenerator() {

    List<Word> words = findAllWords();

    Random random = new Random();
    return words.get(random.nextInt(words.size()));
  }

  @Override
  public Word saveWord(String word, int levelDif) {

    // GAME-05: dictionary entries are normalized to uppercase A-Z and empty
    // or non-letter words are rejected before they can reach a new game.
    if (word == null || word.isBlank()) {
      throw new IllegalArgumentException("word must not be empty");
    }
    String normalized = word.trim().toUpperCase(java.util.Locale.ROOT);
    boolean lettersAndSpacesOnly =
        normalized.chars().allMatch(letter -> letter == ' ' || (letter >= 'A' && letter <= 'Z'));
    boolean hasLetter = normalized.chars().anyMatch(letter -> letter >= 'A' && letter <= 'Z');
    if (!lettersAndSpacesOnly || !hasLetter) {
      throw new IllegalArgumentException("word must contain only letters A-Z and spaces");
    }

    Word savedWord = new Word();
    savedWord.setWordName(normalized);
    savedWord.setLevelDifficulty(levelDif);

    return wordDao.save(savedWord);
  }

  @Override
  public void deleteWord(String word) {

    Word existingWord = wordDao.findBywordName(word);
    wordDao.delete(existingWord);
  }

  @Override
  public List<Word> findAllWords() {

    return wordDao.findAll();
  }

  @Override
  public List<Word> findByPage(int page) {

    Pageable pageWords = PageRequest.of(page - 1, PAGE_SIZE, Sort.by(WORD_NAME_PROPERTY));

    return wordDao.findAll(pageWords).toList();
  }

  @Override
  public long numberPages() {

    long wordCount = wordDao.count();

    boolean exactFit = wordCount % PAGE_SIZE == 0;
    if (exactFit) {
      return wordCount / PAGE_SIZE;
    }

    return wordCount / PAGE_SIZE + 1;
  }
}
