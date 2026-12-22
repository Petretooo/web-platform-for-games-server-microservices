package com.platform.hangman.service.word;

import com.platform.hangman.model.Word;
import java.util.List;

/**
 * The contract for the hangman word pool: generating a random word, reading the pool page by page
 * and managing the words of the pool.
 */
public interface WordService {

  /**
   * Returns one random word from the pool.
   *
   * @return the random word
   */
  Word randomWordGenerator();

  /**
   * Saves one word into the pool.
   *
   * @param word the name of the word to save
   * @param levelDif the difficulty level of the word
   * @return the saved word
   */
  Word saveWord(String word, int levelDif);

  /**
   * Deletes one word from the pool by its name.
   *
   * @param word the name of the word to delete
   */
  void deleteWord(String word);

  /**
   * Returns every word of the pool.
   *
   * @return the list of all words
   */
  List<Word> findAllWords();

  /**
   * Returns one page of the word pool, ordered by word name.
   *
   * @param page the 1-based number of the page to load
   * @param size the number of words per page
   * @return the words of the page
   */
  List<Word> findByPage(int page, int size);

  /**
   * Returns the total number of pages of the word pool at the given page size.
   *
   * @param size the number of words per page
   * @return the number of pages
   */
  long numberPages(int size);
}
