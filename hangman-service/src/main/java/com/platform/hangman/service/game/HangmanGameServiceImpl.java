package com.platform.hangman.service.game;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameUser;
import com.platform.hangman.model.HangmanGameUserId;
import com.platform.hangman.model.Symbol;
import com.platform.hangman.repository.game.GameRepository;
import com.platform.hangman.repository.game.HangmanGameDao;
import com.platform.hangman.service.alphabet.AlphabetService;
import com.platform.hangman.service.word.WordService;
import com.platform.hangman.util.CharacterNotFoundException;
import jakarta.persistence.EntityNotFoundException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
@Transactional
public class HangmanGameServiceImpl implements HangmanGameService {

  /**
   * The number of tries every game starts with. Wire contract of the game rules: must not change.
   */
  static final int INITIAL_TRIES = 5;

  /**
   * The character every uncovered position of the hidden word starts as.
   */
  static final char HIDDEN_CHAR = '_';

  /**
   * The smallest letter of the accepted range. Wire contract of the game rules: must not change.
   */
  static final char FIRST_LETTER = 'A';

  /**
   * The greatest letter of the accepted range. Wire contract of the game rules: must not change.
   */
  static final char LAST_LETTER = 'Z';

  /**
   * The result string returned when the player ran out of tries. Wire contract: must not change.
   */
  static final String GAME_OVER_RESULT = "gameover";

  /**
   * The result string returned when the hidden word was fully uncovered. Wire contract: must not
   * change.
   */
  static final String WIN_RESULT = "win";

  /**
   * The separator appended after every used letter by {@link #getUsedLetters(String)}.
   */
  static final String LETTER_SEPARATOR = ", ";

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

  @Override
  public HangmanGame enterCharacter(String id, String letter) {

    // GAME-05: a guess is exactly one letter. Null, empty, multi-character and
    // non-letter guesses are rejected (mapped to 400 by the API advice)
    // instead of crashing on charAt(0) or silently using only the first char.
    if (letter == null || letter.length() != 1) {
      throw new IllegalArgumentException("letter must be a single character");
    }
    char normalizedLetter = Character.toUpperCase(letter.charAt(0));
    boolean letterInRange = normalizedLetter >= FIRST_LETTER && normalizedLetter <= LAST_LETTER;
    if (!letterInRange) {
      throw new IllegalArgumentException("letter must be between A and Z");
    }
    String normalized = String.valueOf(normalizedLetter);

    HangmanGame game = requireGame(id);

    // GAME-06: guesses are idempotent. A letter already tried (case-insensitively,
    // after normalization) changes nothing - in particular a repeated wrong
    // guess consumes at most one try - and a finished game accepts no more.
    boolean alreadyTried =
        game.getCharacters() != null
            && game.getCharacters().stream()
                .anyMatch(tried -> tried.getLetter() == normalizedLetter);
    boolean terminal =
        game.getNumberTries() <= 0
            || (game.getCurrentWord() != null
                && game.getHiddenWord() != null
                && game.getCurrentWord().contentEquals(new String(game.getHiddenWord())));
    if (alreadyTried || terminal) {
      return game;
    }

    if (game.getCharacters() == null) {
      game.setCharacters(new HashSet<>());
    }
    Symbol character = new Symbol();
    character.setLetter(normalizedLetter);
    game.getCharacters().add(character);
    alphabetService.saveCharacterWithUsed(game.getId(), character, game.getCharacters());

    checkCharacterInWord(game, normalized);

    return game;
  }

  @Override
  public HangmanGame createGame(User user) {

    HangmanGame game = newGame(wordService.randomWordGenerator().getWordName());

    return finishGameCreation(game, user);
  }

  @Override
  public HangmanGame createGameWithWord(User user, String word) {

    HangmanGame game = newGame(word);

    return finishGameCreation(game, user);
  }

  @Override
  public String resultWord(String id) {

    HangmanGame game = requireGame(id);

    boolean outOfTries = game.getNumberTries() <= 0;
    if (outOfTries) {
      return GAME_OVER_RESULT;
    }

    boolean wordSolved = game.getCurrentWord().contentEquals(new String(game.getHiddenWord()));
    if (wordSolved) {
      return WIN_RESULT;
    }

    return null;
  }

  @Override
  public String getUsedLetters(String id) {

    HangmanGame game = requireGame(id);

    String words = "";
    for (Symbol letter : game.getCharacters()) {
      words += letter.getLetter() + LETTER_SEPARATOR;
    }
    return words;
  }

  @Override
  public List<String> getusedLettersArray(String id) {

    HangmanGame game = requireGame(id);

    return game.getCharacters().stream()
        .filter(distinctByKey(Symbol::getLetter))
        .map(e -> String.valueOf(e.getLetter()))
        .collect(Collectors.toList());
  }

  @Override
  public List<Character> getUnusedCharacters(String gameId) {

    HangmanGame game = requireGame(gameId);

    return this.alphabetService.getUnusedCharacters(gameId, game.getCharacters());
  }

  @Override
  public HangmanGame getGame(String id) {

    return requireGame(id);
  }

  /**
   * Loads the game or fails with a 404: the Neo4j DAO returns {@code null} for unknown ids,
   * which used to surface as a 500 (or an empty 200) instead of a not-found.
   *
   * @param id the id of the game to load
   * @return the game with the given id
   * @throws EntityNotFoundException when no game matches the id
   */
  private HangmanGame requireGame(String id) {

    HangmanGame game = gameDao.get(id);
    if (game == null) {
      throw new EntityNotFoundException("Game not found: " + id);
    }
    return game;
  }

  @Override
  public void deleteGame(String id) {

    gameDao.remove(id);
  }

  @Override
  public List<HangmanGame> getRunningGame() {

    return gameDao.getRunningGames();
  }

  private HangmanGame newGame(String word) {

    // GAME-05: normalize dictionary/custom words to uppercase A-Z and reject
    // empty or non-letter words before any substring/hidden-word work.
    String normalizedWord = normalizeWord(word);

    HangmanGame game = new HangmanGame();
    game.setCharacters(new HashSet<Symbol>());
    game.setNumberTries(INITIAL_TRIES);
    game.setCurrentWord(normalizedWord);

    char[] hidden = buildHiddenWord(normalizedWord);
    game.setHiddenWord(hidden);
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
    enterCharacter(game.getId(), firstLetter);
    enterCharacter(game.getId(), lastLetter);

    return game;
  }

  private static String normalizeWord(String word) {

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

  private char[] buildHiddenWord(String word) {

    char[] hidden = new char[word.length()];
    for (int i = 0; i < hidden.length; i++) {
      hidden[i] = HIDDEN_CHAR;
    }
    return hidden;
  }

  private void checkCharacterInWord(HangmanGame game, String letter) {

    boolean letterInWord = game.getCurrentWord().contains(letter);
    if (letterInWord) {
      int index = game.getCurrentWord().indexOf(letter);
      char[] hidden = game.getHiddenWord();
      checkCharacterInRange(index, hidden, game, letter);
      game.setHiddenWord(hidden);
    } else {
      int numberRemaining = game.getNumberTries();
      game.setNumberTries(--numberRemaining);
    }
  }

  private void checkCharacterInRange(int index, char[] hidden, HangmanGame game, String letter) {

    while (index >= 0) {
      try {
        hidden[index] = letter.charAt(0);
      } catch (Exception ex) {
        throw new CharacterNotFoundException("Character not found");
      }
      index = game.getCurrentWord().indexOf(letter, index + 1);
    }
  }

  private static <T> Predicate<T> distinctByKey(Function<? super T, Object> keyExtractor) {

    Map<Object, Boolean> map = new ConcurrentHashMap<>();
    return t -> map.putIfAbsent(keyExtractor.apply(t), Boolean.TRUE) == null;
  }
}
