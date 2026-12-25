package com.platform.hangman.service.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.Symbol;
import com.platform.hangman.model.Word;
import com.platform.hangman.repository.game.GameRepository;
import com.platform.hangman.repository.game.HangmanGameDao;
import com.platform.hangman.service.alphabet.AlphabetService;
import com.platform.hangman.service.word.WordService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class HangmanGameServiceImplTest {

  private static final String GAME_ID = "gameId";

  private static final String WORD_APPLE = "APPLE";
  private static final String HIDDEN_WORD_FULL = "_____";
  private static final String HIDDEN_WORD_AP = "AP___";
  private static final String HIDDEN_WORD_PP = "_PP__";
  private static final String HIDDEN_WORD_A_E = "A___E";

  private static final char HIDDEN_CHAR = '_';

  private static final String LETTER_P = "P";
  private static final String LETTER_Q = "Q";
  private static final String LOWERCASE_P = "p";
  private static final String LETTER_A = "A";
  private static final String LETTER_B = "B";
  private static final String LETTER_C = "C";
  private static final List<Character> UNUSED_CHARACTERS = List.of('D', 'E', 'F');

  private static final String EXPECTED_GAME_OVER_RESULT = "gameover";
  private static final String EXPECTED_WIN_RESULT = "win";
  private static final int INITIAL_TRIES = 5;
  private static final int TWO = 2;
  private static final int THREE = 3;
  private static final int ONE_USER_IN_GAME = 1;

  private static final String FIRST_USER = "firstUser";
  private static final String FIRST_USER_EMAIL = "firstUserEmail";
  private static final String FIRST_USER_PASSWORD = "firstUserPassword";
  private static final String FIRST_USER_ID = "firstUserId";

  @Mock private WordService wordService;

  @Mock private AlphabetService alphabetService;

  @Mock private HangmanGameDao gameDao;

  @Mock private GameRepository gameRepository;

  @InjectMocks private HangmanGameServiceImpl gameService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldEnterCharacterValidCharacter() {

    HangmanGame game = gameWithWord(WORD_APPLE);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    HangmanGame result = gameService.submitLetter(GAME_ID, LETTER_P);

    assertNotNull(result);
    assertEquals(HIDDEN_WORD_PP, new String(game.getHiddenWord()));
    // GAME-11: the write path locks the game row instead of reading it unlocked.
    verify(gameDao).getForUpdate(GAME_ID);
  }

  @Test
  void shouldEnterCharacterLetterNotInWord() {

    HangmanGame game = gameWithWord(WORD_APPLE);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    HangmanGame result = gameService.submitLetter(GAME_ID, LETTER_Q);

    assertNotNull(result);
    assertEquals(HIDDEN_WORD_FULL, new String(game.getHiddenWord()));
  }

  @Test
  void shouldNormalizeLowercaseLetter() {

    HangmanGame game = gameWithWord(WORD_APPLE);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    HangmanGame result = gameService.submitLetter(GAME_ID, LOWERCASE_P);

    assertNotNull(result);
    assertEquals(HIDDEN_WORD_PP, new String(game.getHiddenWord()));
  }

  @Test
  void shouldConsumeOnlyOneTryForRepeatedWrongGuess() {

    HangmanGame game = gameWithWord(WORD_APPLE);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    gameService.submitLetter(GAME_ID, LETTER_Q);
    gameService.submitLetter(GAME_ID, LETTER_Q);
    gameService.submitLetter(GAME_ID, "q"); // same letter, different case

    assertEquals(INITIAL_TRIES - 1, game.getNumberTries());
    assertEquals(1, game.getCharacters().size());
  }

  @Test
  void shouldIgnoreRepeatedCorrectGuess() {

    HangmanGame game = gameWithWord(WORD_APPLE);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    gameService.submitLetter(GAME_ID, LETTER_P);
    gameService.submitLetter(GAME_ID, LETTER_P);

    assertEquals(HIDDEN_WORD_PP, new String(game.getHiddenWord()));
    assertEquals(1, game.getCharacters().size());
    assertEquals(INITIAL_TRIES, game.getNumberTries());
  }

  @Test
  void shouldIgnoreGuessesAfterGameFinished() {

    HangmanGame game = gameWithWord(WORD_APPLE);
    game.setNumberTries(0);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    gameService.submitLetter(GAME_ID, LETTER_P);

    assertEquals(HIDDEN_WORD_FULL, new String(game.getHiddenWord()));
    assertTrue(game.getCharacters().isEmpty());
  }

  @Test
  void shouldRejectInvalidGuesses() {

    HangmanGame game = gameWithWord(WORD_APPLE);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    String[] invalidGuesses = {null, "", "PP", "1", " "};
    for (String invalidGuess : invalidGuesses) {
      org.junit.jupiter.api.Assertions.assertThrows(
          IllegalArgumentException.class, () -> gameService.submitLetter(GAME_ID, invalidGuess));
    }
    assertEquals(HIDDEN_WORD_FULL, new String(game.getHiddenWord()));
    assertTrue(game.getCharacters().isEmpty());
  }

  @Test
  void shouldRejectInvalidWords() {

    String[] invalidWords = {null, "", " ", "APPLE1", "APPLE!"};
    for (String invalidWord : invalidWords) {
      org.junit.jupiter.api.Assertions.assertThrows(
          IllegalArgumentException.class,
          () -> gameService.createGameWithWord(firstUser(), invalidWord));
    }
  }

  @Test
  void shouldNormalizeLowercaseWord() {

    when(gameRepository.save(any(HangmanGame.class)))
        .thenAnswer(invocation -> {
          HangmanGame saved = invocation.getArgument(0);
          saved.setId(GAME_ID);
          return saved;
        });
    when(gameDao.get(GAME_ID)).thenReturn(gameWithWord(WORD_APPLE));
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(gameWithWord(WORD_APPLE));

    HangmanGame result = gameService.createGameWithWord(firstUser(), "apple");

    assertNotNull(result);
    assertEquals(WORD_APPLE, result.getCurrentWord());
  }

  @Test
  void shouldCreateGame() {

    Word word = new Word();
    word.setWordName(WORD_APPLE);

    HangmanGame savedGame = gameWithWord(WORD_APPLE);

    when(wordService.generateRandomWord()).thenReturn(word);
    when(gameRepository.save(any(HangmanGame.class))).thenReturn(savedGame);
    when(gameDao.get(GAME_ID)).thenReturn(savedGame);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(savedGame);

    HangmanGame result = gameService.createGame(firstUser());

    assertNotNull(result);
    assertEquals(WORD_APPLE, result.getCurrentWord());
    assertEquals(INITIAL_TRIES, result.getNumberTries());
    assertEquals(ONE_USER_IN_GAME, result.getUsers().size());
    assertEquals(HIDDEN_WORD_A_E, new String(result.getHiddenWord()));
    verify(alphabetService).setGameAlphabet(GAME_ID);
    verify(alphabetService, times(TWO))
        .saveCharacterWithUsedLetters(eq(GAME_ID), any(Symbol.class), anySet());
  }

  @Test
  void shouldCreateGameWithWord() {

    HangmanGame savedGame = gameWithWord(WORD_APPLE);

    when(gameRepository.save(any(HangmanGame.class))).thenReturn(savedGame);
    when(gameDao.get(GAME_ID)).thenReturn(savedGame);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(savedGame);

    HangmanGame result = gameService.createGameWithWord(firstUser(), WORD_APPLE);

    assertNotNull(result);
    assertEquals(WORD_APPLE, result.getCurrentWord());
    assertEquals(INITIAL_TRIES, result.getNumberTries());
    assertEquals(ONE_USER_IN_GAME, result.getUsers().size());
    verify(alphabetService).setGameAlphabet(GAME_ID);
  }

  @Test
  void shouldResultGameover() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCurrentWord(WORD_APPLE);
    game.setHiddenWord(HIDDEN_WORD_AP.toCharArray());

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    String result = gameService.getResultWord(GAME_ID);

    assertEquals(EXPECTED_GAME_OVER_RESULT, result);
  }

  @Test
  void shouldResultWin() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCurrentWord(WORD_APPLE);
    game.setHiddenWord(WORD_APPLE.toCharArray());
    game.setNumberTries(INITIAL_TRIES);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    String result = gameService.getResultWord(GAME_ID);

    assertEquals(EXPECTED_WIN_RESULT, result);
  }

  @Test
  void shouldResultNullWhenGameNotFinished() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCurrentWord(WORD_APPLE);
    game.setHiddenWord(HIDDEN_WORD_A_E.toCharArray());
    game.setNumberTries(INITIAL_TRIES);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    String result = gameService.getResultWord(GAME_ID);

    assertNull(result);
  }

  @Test
  void shouldGetUsedLetters() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCharacters(new HashSet<>());
    game.getCharacters().add(symbol(LETTER_A));
    game.getCharacters().add(symbol(LETTER_B));
    game.getCharacters().add(symbol(LETTER_C));

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    List<String> result = gameService.getUsedLetters(GAME_ID);

    assertEquals(THREE, result.size());
    assertTrue(result.contains(LETTER_A));
    assertTrue(result.contains(LETTER_B));
    assertTrue(result.contains(LETTER_C));
  }

  @Test
  void shouldGetUnusedCharacters() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCharacters(new HashSet<>());
    game.getCharacters().add(symbol(LETTER_A));
    game.getCharacters().add(symbol(LETTER_B));
    game.getCharacters().add(symbol(LETTER_C));

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);
    when(alphabetService.getUnusedLetters(eq(GAME_ID), anySet())).thenReturn(UNUSED_CHARACTERS);

    List<Character> result = gameService.getUnusedLetters(GAME_ID);

    assertNotNull(result);
    assertEquals(THREE, result.size());
  }

  @Test
  void shouldGetGame() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);

    when(gameDao.get(GAME_ID)).thenReturn(game);
    when(gameDao.getForUpdate(GAME_ID)).thenReturn(game);

    HangmanGame result = gameService.getGame(GAME_ID);

    assertNotNull(result);
    assertEquals(game, result);
  }

  @Test
  void shouldDeleteGame() {

    gameService.deleteGame(GAME_ID);

    verify(gameDao).remove(GAME_ID);
  }

  @Test
  void shouldGetRunningGame() {

    List<HangmanGame> games = new ArrayList<>();
    games.add(new HangmanGame());
    games.add(new HangmanGame());

    when(gameDao.getRunningGames()).thenReturn(games);

    List<HangmanGame> result = gameService.getRunningGames();

    assertNotNull(result);
    assertEquals(TWO, result.size());
    assertTrue(result.containsAll(games));
  }

  private HangmanGame gameWithWord(String word) {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCharacters(new HashSet<>());
    game.setNumberTries(INITIAL_TRIES);
    game.setCurrentWord(word);
    game.setHiddenWord(hiddenChars(word));
    game.setUsers(new HashSet<>());

    return game;
  }

  private char[] hiddenChars(String word) {

    char[] hidden = new char[word.length()];
    Arrays.fill(hidden, HIDDEN_CHAR);
    return hidden;
  }

  private Symbol symbol(String letter) {

    Symbol symbol = new Symbol();
    symbol.setLetter(letter.charAt(0));
    return symbol;
  }

  private User firstUser() {

    User user = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    user.setUserId(FIRST_USER_ID);
    return user;
  }
}
