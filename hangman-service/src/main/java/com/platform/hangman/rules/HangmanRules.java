package com.platform.hangman.rules;

import java.util.Locale;

/**
 * The pure rules of hangman (CODE-01): letter and word validation, hidden-word construction,
 * guess application, terminal-state detection and the multiplayer match outcome. No persistence,
 * no clients, no Spring — every method is a function of its arguments, so the rules are
 * unit-testable in isolation and the game services only orchestrate loading, persisting and
 * publishing.
 */
public final class HangmanRules {

  /**
   * The number of tries every game starts with. Wire contract of the game rules: must not change.
   */
  public static final int INITIAL_TRIES = 5;

  /**
   * The character every uncovered position of the hidden word starts as.
   */
  public static final char HIDDEN_CHAR = '_';

  /**
   * The smallest letter of the accepted range. Wire contract of the game rules: must not change.
   */
  public static final char FIRST_LETTER = 'A';

  /**
   * The greatest letter of the accepted range. Wire contract of the game rules: must not change.
   */
  public static final char LAST_LETTER = 'Z';

  /**
   * The result string returned when the player ran out of tries. Wire contract: must not change.
   */
  public static final String GAME_OVER_RESULT = "gameover";

  /**
   * The result string returned when the hidden word was fully uncovered. Wire contract: must not
   * change.
   */
  public static final String WIN_RESULT = "win";

  private HangmanRules() {}

  /**
   * Validates and normalizes a single-letter guess (GAME-05): exactly one character, an A-Z
   * letter after upper-casing.
   *
   * @param letter the guess as sent by the client
   * @return the normalized uppercase letter
   * @throws IllegalArgumentException when the guess is not exactly one A-Z letter
   */
  public static char normalizeLetter(String letter) {

    if (letter == null || letter.length() != 1) {
      throw new IllegalArgumentException("letter must be a single character");
    }
    char normalizedLetter = Character.toUpperCase(letter.charAt(0));
    boolean letterInRange = normalizedLetter >= FIRST_LETTER && normalizedLetter <= LAST_LETTER;
    if (!letterInRange) {
      throw new IllegalArgumentException("letter must be between A and Z");
    }
    return normalizedLetter;
  }

  /**
   * Validates and normalizes a dictionary or custom word (GAME-05): non-empty, letters A-Z and
   * spaces only, at least one letter.
   *
   * @param word the word as supplied
   * @return the normalized uppercase word
   * @throws IllegalArgumentException when the word is empty or contains other characters
   */
  public static String normalizeWord(String word) {

    if (word == null || word.isBlank()) {
      throw new IllegalArgumentException("word must not be empty");
    }
    String normalized = word.trim().toUpperCase(Locale.ROOT);
    boolean lettersAndSpacesOnly =
        normalized
            .chars()
            .allMatch(letter -> letter == ' ' || (letter >= FIRST_LETTER && letter <= LAST_LETTER));
    boolean hasLetter =
        normalized.chars().anyMatch(letter -> letter >= FIRST_LETTER && letter <= LAST_LETTER);
    if (!lettersAndSpacesOnly || !hasLetter) {
      throw new IllegalArgumentException("word must contain only letters A-Z and spaces");
    }
    return normalized;
  }

  /**
   * Builds the hidden word for a normalized word: one {@link #HIDDEN_CHAR} per position.
   *
   * @param word the normalized word
   * @return the hidden word
   */
  public static char[] buildHiddenWord(String word) {

    char[] hidden = new char[word.length()];
    for (int i = 0; i < hidden.length; i++) {
      hidden[i] = HIDDEN_CHAR;
    }
    return hidden;
  }

  /**
   * Applies a correct guess to the hidden word, revealing every occurrence of the letter.
   *
   * @param currentWord the normalized word
   * @param hiddenWord the current hidden word
   * @param letter the guessed letter
   * @return the hidden word with all occurrences of the letter revealed
   */
  public static char[] revealLetter(String currentWord, char[] hiddenWord, char letter) {

    char[] revealed = hiddenWord.clone();
    int index = currentWord.indexOf(letter);
    while (index >= 0) {
      revealed[index] = letter;
      index = currentWord.indexOf(letter, index + 1);
    }
    return revealed;
  }

  /**
   * Whether the hidden word is fully uncovered.
   *
   * @param currentWord the normalized word
   * @param hiddenWord the current hidden word
   * @return true when every position is uncovered
   */
  public static boolean isSolved(String currentWord, char... hiddenWord) {

    return currentWord != null
        && hiddenWord != null
        && currentWord.contentEquals(new String(hiddenWord));
  }

  /**
   * Whether the game is finished: out of tries or the word solved.
   *
   * @param numberTries tries remaining
   * @param currentWord the normalized word
   * @param hiddenWord the current hidden word
   * @return true when no further guess may be applied
   */
  public static boolean isTerminal(int numberTries, String currentWord, char... hiddenWord) {

    return numberTries <= 0 || isSolved(currentWord, hiddenWord);
  }

  /**
   * The result string of a finished game, or null while it is still ongoing.
   *
   * @param numberTries tries remaining
   * @param currentWord the normalized word
   * @param hiddenWord the current hidden word
   * @return {@code "gameover"} when out of tries, {@code "win"} when solved, else null
   */
  public static String resultWord(int numberTries, String currentWord, char... hiddenWord) {

    if (numberTries <= 0) {
      return GAME_OVER_RESULT;
    }
    if (isSolved(currentWord, hiddenWord)) {
      return WIN_RESULT;
    }
    return null;
  }

  /**
   * Decides a multiplayer match from authoritative state before any stats are saved
   * (GAME-08 parallel-guessing rules, first match wins):
   *
   * <ol>
   *   <li>Both players solved their word: DRAW.
   *   <li>Exactly one player solved their word: that player wins, even if the other player is
   *       also out of tries (a solved word beats exhaustion).
   *   <li>Both players are out of tries: DRAW.
   *   <li>Exactly one player is out of tries: the other player wins.
   *   <li>Otherwise the match is ONGOING.
   * </ol>
   *
   * @param userSolved whether the acting player solved their word
   * @param userOutOfTries whether the acting player is out of tries
   * @param competitorSolved whether the competitor solved their word
   * @param competitorOutOfTries whether the competitor is out of tries
   * @return the match outcome
   */
  public static MatchOutcome decideOutcome(
      boolean userSolved,
      boolean userOutOfTries,
      boolean competitorSolved,
      boolean competitorOutOfTries) {

    if (userSolved && competitorSolved) {
      return MatchOutcome.DRAW;
    }
    if (userSolved) {
      return MatchOutcome.WORD_SOLVED;
    }
    if (competitorSolved) {
      return MatchOutcome.COMPETITOR_WORD_SOLVED;
    }
    if (userOutOfTries && competitorOutOfTries) {
      return MatchOutcome.DRAW;
    }
    if (userOutOfTries) {
      return MatchOutcome.SENDER_OUT_OF_TRIES;
    }
    if (competitorOutOfTries) {
      return MatchOutcome.COMPETITOR_OUT_OF_TRIES;
    }
    return MatchOutcome.ONGOING;
  }

  /**
   * Terminal outcome of a multiplayer match, decided before any stats are saved.
   */
  public enum MatchOutcome {
    DRAW,
    SENDER_OUT_OF_TRIES,
    COMPETITOR_OUT_OF_TRIES,
    WORD_SOLVED,
    COMPETITOR_WORD_SOLVED,
    ONGOING
  }
}
