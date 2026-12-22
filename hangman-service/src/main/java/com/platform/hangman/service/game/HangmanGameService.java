package com.platform.hangman.service.game;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import java.util.List;

/**
 * The contract for the standalone hangman games: creating and reading them, entering letters,
 * reading the used and unused letters of the alphabet, and listing the running games.
 */
public interface HangmanGameService {

  /**
   * Creates one game for the user, with a random word from the pool.
   *
   * @param user the player the game is created for
   * @return the created game
   */
  HangmanGame createGame(User user);

  /**
   * Returns one game by its database id.
   *
   * @param id the id of the game to load
   * @return the game with the given id, or null when no game matches
   */
  HangmanGame getGame(String id);

  /**
   * Deletes one game by its database id.
   *
   * @param id the id of the game to delete
   */
  void deleteGame(String id);

  /**
   * Enters one letter into the game, updating the hidden word and the tries.
   *
   * @param id the id of the game to enter the letter into
   * @param letter the letter entered into the game
   * @return the game after the letter was entered
   */
  HangmanGame enterCharacter(String id, String letter);

  /**
   * Returns the result of the game: the solved word when the game is won, or the result string
   * when the player ran out of tries.
   *
   * @param id the id of the game to check
   * @return the result of the game, or null while the game runs on
   */
  String resultWord(String id);

  /**
   * Returns the letters tried in the game as one concatenated string.
   *
   * @param id the id of the game to read
   * @return the tried letters of the game as a string
   */
  String getUsedLetters(String id);

  /**
   * Returns every game that is still running.
   *
   * @return the list of running games
   */
  List<HangmanGame> getRunningGame();

  /**
   * Returns the letters tried in the game as a list of single-letter strings.
   *
   * @param id the id of the game to read
   * @return the tried letters of the game
   */
  List<String> getusedLettersArray(String id);

  /**
   * Creates one game for the user with the given word instead of a random one.
   *
   * @param user the player the game is created for
   * @param word the answer word of the game
   * @return the created game
   */
  HangmanGame createGameWithWord(User user, String word);

  /**
   * Returns the letters the player has not tried yet in the game.
   *
   * @param gameId the id of the game to read
   * @return the unused letters of the game
   */
  List<Character> getUnusedCharacters(String gameId);
}
