package com.platform.hangman.repository.word;

import com.platform.hangman.model.Word;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * The Spring Data repository over the hangman word pool.
 */
@Repository
public interface WordDao extends JpaRepository<Word, String> {

  /**
   * Finds one word by its exact name.
   *
   * @param name the word to look up
   * @return the word, or {@code null} when the pool has no such word
   */
  Word findBywordName(String name);
}
