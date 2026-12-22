package com.platform.hangman.service.alphabet;

import com.platform.hangman.model.Symbol;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The contract for the per-game hangman alphabet: opening a fresh alphabet for a game, reading
 * the current alphabet of a game, recording tried characters and listing the unused letters.
 */
public interface AlphabetService {

  /**
   * Opens a fresh alphabet for the game, with every letter of A to Z unused.
   *
   * @param gameId the id of the game to open the alphabet for
   */
  void setGameAlphabet(String gameId);

  /**
   * Returns the current alphabet of the game, mapping every letter to its used state.
   *
   * @param gameId the id of the game to read
   * @return the alphabet of the game, or null when none was opened
   */
  Map<Character, Boolean> getCurrentGameAlphabet(String gameId);

  /**
   * Records one tried character, saving it and marking its letter as used.
   *
   * @param gameId the id of the game the character was tried in
   * @param character the tried character to record
   */
  void saveCharacter(String gameId, Symbol character);

  /**
   * Returns the letters the player has not tried yet in the game.
   *
   * @param gameId the id of the game to read
   * @return the unused letters of the game
   */
  List<Character> getUnusedCharacters(String gameId);

  /**
   * Returns the letters the player has not tried yet in the game, opening the alphabet and marking
   * the given used letters first when none was opened yet.
   *
   * @param gameId the id of the game to read
   * @param usedLetters the letters already tried in the game
   * @return the unused letters of the game
   */
  List<Character> getUnusedCharacters(String gameId, Set<Symbol> usedLetters);

  /**
   * Records one tried character after priming the alphabet with the letters already used.
   *
   * @param gameId the id of the game the character was tried in
   * @param character the tried character to record
   * @param usedLetters the letters already tried in the game
   */
  void saveCharacterWithUsed(String gameId, Symbol character, Set<Symbol> usedLetters);
}
