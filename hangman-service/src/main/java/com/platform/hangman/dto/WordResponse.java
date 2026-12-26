package com.platform.hangman.dto;

import com.platform.hangman.model.Word;
import java.util.List;

/**
 * The public word-pool representation returned by the words API
 * (API-01). Immutable and built by an explicit mapper from the
 * persisted {@link Word}.
 *
 * @param wordId the database identifier of the word row
 * @param wordName the word itself
 * @param levelDifficulty the difficulty level of the word
 */
public record WordResponse(String wordId, String wordName, int levelDifficulty) {

  /**
   * One page of the word pool: the words of the page and the total
   * number of pages.
   *
   * @param words the words of the requested page
   * @param pageCount the total number of pages of the word pool
   */
  public record WordPageResponse(List<WordResponse> words, long pageCount) {

    // Defensive copies (CI-04 SpotBugs EI_EXPOSE_REP).
    public WordPageResponse {
      if (words != null) {
        words = List.copyOf(words);
      }
    }

    @Override
    public List<WordResponse> words() {
      return words == null ? null : List.copyOf(words);
    }
  }

  /**
   * Maps a persisted word to its public representation.
   *
   * @param word the persisted word to map
   * @return the public representation
   */
  public static WordResponse from(Word word) {

    return new WordResponse(word.getWordId(), word.getWordName(), word.getLevelDifficulty());
  }
}
