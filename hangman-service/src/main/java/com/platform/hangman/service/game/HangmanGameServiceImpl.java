package com.platform.hangman.service.game;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameUser;
import com.platform.hangman.model.HangmanGameUserId;
import com.platform.hangman.model.Symbol;
import com.platform.hangman.repository.game.GameRepository;
import com.platform.hangman.repository.game.HangmanGameDao;
import com.platform.hangman.rules.HangmanRules;
import com.platform.hangman.service.alphabet.AlphabetService;
import com.platform.hangman.service.word.WordService;
import jakarta.persistence.EntityNotFoundException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The game logic of the standalone hangman games: a game is opened with a random word from the
 * pool, the first and the last letter of the word are revealed for free, and every entered letter
 * either uncovers its occurrences in the hidden word or costs one of the five tries.
 *
 * <p>Only uppercase letters (A to Z) are accepted; anything else is ignored without changing the
 * game. The game state lives in the database through {@link HangmanGameDao} and
 * {@link GameRepository}, while the per-game alphabet lives in {@link AlphabetService}.
 */
@Service
@Transactional(readOnly = true)
public class HangmanGameServiceImpl implements HangmanGameService {

  // The game-rule constants (tries, letter range, result strings) live in HangmanRules.

  /**
   * The service generating the random words of the pool.
   */
  private final WordService wordService;

  /**
   * The service managing the per-game alphabet.
   */
  private final AlphabetService alphabetService;

  /**
   * The data-access object reading and removing the games.
   */
  private final HangmanGameDao gameDao;

  /**
   * The repository persisting the games.
   */
  private final GameRepository gameRepository;

  /**
   * Constructs the service over the word service, the alphabet service, the game DAO and the game
   * repository.
   *
   * @param wordService the service generating the random words of the pool
   * @param alphabetService the service managing the per-game alphabet
   * @param gameDao the data-access object reading and removing the games
   * @param gameRepository the repository persisting the games
   */
  public HangmanGameServiceImpl(
      WordService wordService,
      AlphabetService alphabetService,
      HangmanGameDao gameDao,
      GameRepository gameRepository) {

    this.wordService = wordService;
    this.alphabetService = alphabetService;
    this.gameDao = gameDao;
    this.gameRepository = gameRepository;
  }

  @Transactional
  @Override
  public HangmanGame submitLetter(String gameId, String letter) {

    // GAME-05: a guess is exactly one letter. Null, empty, multi-character and
    // non-letter guesses are rejected (mapped to 400 by the API advice)
    // instead of crashing on charAt(0) or silently using only the first char.
    char normalizedLetter = HangmanRules.normalizeLetter(letter);
    String normalized = String.valueOf(normalizedLetter);

    // GAME-11: lock the game row first, so concurrent submissions serialize and a
    // repeated wrong guess consumes at most one try.
    HangmanGame game = requireGameForUpdate(gameId);

    // GAME-06: guesses are idempotent. A letter already tried (case-insensitively,
    // after normalization) changes nothing - in particular a repeated wrong
    // guess consumes at most one try - and a finished game accepts no more.
    boolean alreadyTried =
        game.getCharacters() != null
            && game.getCharacters().stream()
                .anyMatch(tried -> tried.getLetter() == normalizedLetter);
    boolean terminal =
        HangmanRules.isTerminal(game.getNumberTries(), game.getCurrentWord(), game.getHiddenWord());
    if (alreadyTried || terminal) {
      return game;
    }

    if (game.getCharacters() == null) {
      game.setCharacters(new HashSet<>());
    }
    Symbol character = new Symbol();
    character.setLetter(normalizedLetter);
    game.getCharacters().add(character);
    alphabetService.saveCharacterWithUsedLetters(game.getId(), character, game.getCharacters());

    checkCharacterInWord(game, normalized);

    return game;
  }

  @Transactional
  @Override
  public HangmanGame createGame(User user) {

    HangmanGame game = newGame(wordService.generateRandomWord().getWordName());

    return finishGameCreation(game, user);
  }

  @Transactional
  @Override
  public HangmanGame createGameWithWord(User user, String word) {

    HangmanGame game = newGame(word);

    return finishGameCreation(game, user);
  }

  @Override
  public String getResultWord(String gameId) {

    HangmanGame game = requireGame(gameId);

    return HangmanRules.resultWord(
        game.getNumberTries(), game.getCurrentWord(), game.getHiddenWord());
  }

  @Override
  public List<String> getUsedLetters(String gameId) {

    HangmanGame game = requireGame(gameId);

    return game.getCharacters().stream()
        .filter(distinctByKey(Symbol::getLetter))
        .map(e -> String.valueOf(e.getLetter()))
        .collect(Collectors.toList());
  }

  @Override
  public List<Character> getUnusedLetters(String gameId) {

    HangmanGame game = requireGame(gameId);

    return this.alphabetService.getUnusedLetters(gameId, game.getCharacters());
  }

  @Override
  public HangmanGame getGame(String gameId) {

    return requireGame(gameId);
  }

  /**
   * Loads the game or fails with a 404: the Neo4j DAO returns {@code null} for unknown ids,
   * which used to surface as a 500 (or an empty 200) instead of a not-found.
   *
   * @param gameId the id of the game to load
   * @return the game with the given id
   * @throws EntityNotFoundException when no game matches the gameId
   */
  private HangmanGame requireGame(String gameId) {

    HangmanGame game = gameDao.get(gameId);
    if (game == null) {
      throw new EntityNotFoundException("Game not found: " + gameId);
    }
    return game;
  }

  private HangmanGame requireGameForUpdate(String gameId) {

    HangmanGame game = gameDao.getForUpdate(gameId);
    if (game == null) {
      throw new EntityNotFoundException("Game not found: " + gameId);
    }
    return game;
  }

  @Transactional
  @Override
  public void deleteGame(String gameId) {

    gameDao.remove(gameId);
  }

  @Override
  public List<HangmanGame> getRunningGames() {

    return gameDao.getRunningGames();
  }

  private HangmanGame newGame(String word) {

    // GAME-05: normalize dictionary/custom words to uppercase A-Z and reject
    // empty or non-letter words before any substring/hidden-word work.
    String normalizedWord = HangmanRules.normalizeWord(word);

    HangmanGame game = new HangmanGame();
    game.setCharacters(new HashSet<Symbol>());
    game.setNumberTries(HangmanRules.INITIAL_TRIES);
    game.setCurrentWord(normalizedWord);

    game.setHiddenWord(HangmanRules.buildHiddenWord(normalizedWord));
    game.setUsers(new HashSet<HangmanGameUser>());

    return gameRepository.save(game);
  }

  private HangmanGame finishGameCreation(HangmanGame game, User user) {

    HangmanGameUserId id = new HangmanGameUserId();
    id.setGameId(game.getId());
    id.setUserId(user.getUserId());

    game.getUsers().add(new HangmanGameUser(id));

    alphabetService.setGameAlphabet(game.getId());

    String firstLetter = game.getCurrentWord().substring(0, 1);
    String lastLetter = game.getCurrentWord().substring(game.getCurrentWord().length() - 1);
    submitLetter(game.getId(), firstLetter);
    submitLetter(game.getId(), lastLetter);

    return game;
  }

  private void checkCharacterInWord(HangmanGame game, String letter) {

    boolean letterInWord = game.getCurrentWord().contains(letter);
    if (letterInWord) {
      game.setHiddenWord(
          HangmanRules.revealLetter(game.getCurrentWord(), game.getHiddenWord(), letter.charAt(0)));
    } else {
      game.setNumberTries(game.getNumberTries() - 1);
    }
  }

  private static <T> Predicate<T> distinctByKey(Function<? super T, Object> keyExtractor) {

    Map<Object, Boolean> map = new ConcurrentHashMap<>();
    return t -> map.putIfAbsent(keyExtractor.apply(t), Boolean.TRUE) == null;
  }
}
