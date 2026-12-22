package com.platform.hangman.dto;

import com.platform.hangman.model.Word;
import java.util.List;
import lombok.Data;

/**
 * A page of the word pool served by the words endpoint: the words of the page and the total number
 * of pages.
 */
@Data
public class WordDto {

  /** The words of the requested page. */
  private List<Word> words;

  /** The total number of pages of the word pool. */
  private long pageCount;
}
