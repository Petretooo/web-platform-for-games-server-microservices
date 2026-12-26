package com.platform.hangman.service.word;

import com.platform.hangman.model.Word;
import com.platform.hangman.repository.word.WordDao;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
@Transactional(readOnly = true)
public class WordServiceImpl implements WordService {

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
  public Word generateRandomWord() {

    List<Word> words = findAllWords();

    return words.get(ThreadLocalRandom.current().nextInt(words.size()));
  }

  @Transactional
  @Override
  public Word saveWord(String word, int level) {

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
    savedWord.setLevelDifficulty(level);

    return wordDao.save(savedWord);
  }

  @Transactional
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
  public List<Word> findByPage(int page, int size) {

    Pageable pageWords = PageRequest.of(page - 1, size, Sort.by(WORD_NAME_PROPERTY));

    return wordDao.findAll(pageWords).toList();
  }

  @Override
  public long numberOfPages(int size) {

    long wordCount = wordDao.count();

    boolean exactFit = wordCount % size == 0;
    if (exactFit) {
      return wordCount / size;
    }

    return wordCount / size + 1;
  }
}
