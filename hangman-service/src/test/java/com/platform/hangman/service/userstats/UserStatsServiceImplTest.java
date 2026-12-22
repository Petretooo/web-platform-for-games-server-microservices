package com.platform.hangman.service.userstats;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.HangmanGameUser;
import com.platform.hangman.model.HangmanGameUserId;
import com.platform.hangman.model.UserStats;
import com.platform.hangman.repository.gamestats.GameStatsDao;
import com.platform.hangman.repository.userstats.UserStatsDao;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class UserStatsServiceImplTest {

  private static final String USER_STATS_ID = "userStatsId";
  private static final String FIRST_GAME_ID = "firstGameId";
  private static final String SECOND_GAME_ID = "secondGameId";
  private static final String WORD = "word";

  private static final String FIRST_USER_ID = "firstUserId";
  private static final String FIRST_USER = "firstUser";
  private static final String FIRST_USER_EMAIL = "firstUserEmail";
  private static final String FIRST_USER_PASSWORD = "firstUserPassword";

  private static final String SECOND_USER_ID = "secondUserId";

  private static final String NOT_FOUND_MESSAGE = "User stats not found: " + USER_STATS_ID;

  private static final char LETTER_W = 'w';
  private static final char LETTER_O = 'o';
  private static final char LETTER_R = 'r';
  private static final char LETTER_D = 'd';
  private static final char HIDDEN_CHAR = '_';

  private static final int UNSCORED = 0;
  private static final int TWO_WRONG_TRIES = 2;

  private static final int EXPECTED_SCORE = 437;

  private static final int NO_WRONG_TRIES = 0;
  private static final int ONE_WRONG_TRY = 1;
  private static final int THREE_WRONG_TRIES = 3;
  private static final int FOUR_WRONG_TRIES = 4;
  private static final int FIVE_WRONG_TRIES = 5;

  private static final int SCORE_ZERO_WRONG_TRIES = 662;
  private static final int SCORE_ONE_WRONG_TRY = 562;
  private static final int SCORE_TWO_WRONG_TRIES = 462;
  private static final int SCORE_THREE_WRONG_TRIES = 362;
  private static final int SCORE_FOUR_WRONG_TRIES = 262;
  private static final int SCORE_FIVE_WRONG_TRIES = 112;

  @Mock private UserStatsDao userStatsDao;

  @Mock private GameStatsDao gameStatsDao;

  @InjectMocks private UserStatsServiceImpl userStatsService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldGetUserStats() {

    UserStats expectedUserStats = new UserStats();

    when(userStatsDao.findById(USER_STATS_ID)).thenReturn(Optional.of(expectedUserStats));

    UserStats result = userStatsService.getByGameStatsId(USER_STATS_ID);

    assertNotNull(result);
    assertEquals(expectedUserStats, result);
  }

  @Test
  void shouldThrowWhenGetUserStatsMissing() {

    when(userStatsDao.findById(USER_STATS_ID)).thenReturn(Optional.empty());

    EntityNotFoundException exception =
        assertThrows(
            EntityNotFoundException.class, () -> userStatsService.getByGameStatsId(USER_STATS_ID));

    assertEquals(NOT_FOUND_MESSAGE, exception.getMessage());
  }

  @Test
  void shouldSaveUserStats() {

    User user = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    UserStats expectedUserStats = new UserStats();
    expectedUserStats.setUserId(user.getUserId());
    expectedUserStats.setWord(WORD);

    when(userStatsDao.save(any(UserStats.class))).thenReturn(expectedUserStats);

    UserStats result = userStatsService.saveForUser(user, WORD);

    assertNotNull(result);
    assertEquals(expectedUserStats, result);
  }

  @Test
  void shouldUpdateUserStats() {

    HangmanGame game =
        game(FIRST_GAME_ID, WORD, new char[] {LETTER_W, HIDDEN_CHAR, LETTER_R, LETTER_D});

    HangmanGameStats gameStats = new HangmanGameStats();
    gameStats.setWrongTries(TWO_WRONG_TRIES);

    Set<HangmanGameUser> users =
        Set.of(gameUser(FIRST_USER_ID, FIRST_GAME_ID), gameUser(SECOND_USER_ID, FIRST_GAME_ID));
    game.setUsers(users);

    UserStats userStats1 = new UserStats();
    userStats1.setScore(UNSCORED);
    userStats1.setWord(WORD);

    List<UserStats> userStatsList = new ArrayList<>();
    userStatsList.add(userStats1);

    when(gameStatsDao.findByGameId(game.getId())).thenReturn(gameStats);
    when(userStatsDao.findByIdUserStats(FIRST_USER_ID)).thenReturn(userStatsList);
    when(userStatsDao.findByIdUserStats(SECOND_USER_ID)).thenReturn(new ArrayList<>());

    UserStats result = userStatsService.updateForGame(game);

    assertNotNull(result);
    assertEquals(userStats1, result);
    assertEquals(EXPECTED_SCORE, result.getScore());
  }

  @Test
  void shouldUpdateWithNoWrongTriesBonus() {

    UserStats result = updateWithFullyUncoveredWord(NO_WRONG_TRIES);

    assertEquals(SCORE_ZERO_WRONG_TRIES, result.getScore());
  }

  @Test
  void shouldUpdateWithOneWrongTryBonus() {

    UserStats result = updateWithFullyUncoveredWord(ONE_WRONG_TRY);

    assertEquals(SCORE_ONE_WRONG_TRY, result.getScore());
  }

  @Test
  void shouldUpdateWithTwoWrongTriesBonus() {

    UserStats result = updateWithFullyUncoveredWord(TWO_WRONG_TRIES);

    assertEquals(SCORE_TWO_WRONG_TRIES, result.getScore());
  }

  @Test
  void shouldUpdateWithThreeWrongTriesBonus() {

    UserStats result = updateWithFullyUncoveredWord(THREE_WRONG_TRIES);

    assertEquals(SCORE_THREE_WRONG_TRIES, result.getScore());
  }

  @Test
  void shouldUpdateWithFourWrongTriesBonus() {

    UserStats result = updateWithFullyUncoveredWord(FOUR_WRONG_TRIES);

    assertEquals(SCORE_FOUR_WRONG_TRIES, result.getScore());
  }

  @Test
  void shouldUpdateWithoutBonusForFiveWrongTries() {

    UserStats result = updateWithFullyUncoveredWord(FIVE_WRONG_TRIES);

    assertEquals(SCORE_FIVE_WRONG_TRIES, result.getScore());
  }

  @Test
  void shouldReturnNullWhenUpdateHasNoScoreableStats() {

    HangmanGame game =
        game(FIRST_GAME_ID, WORD, new char[] {LETTER_W, HIDDEN_CHAR, LETTER_R, LETTER_D});

    HangmanGameStats gameStats = new HangmanGameStats();
    gameStats.setWrongTries(TWO_WRONG_TRIES);

    game.setUsers(Set.of(gameUser(FIRST_USER_ID, FIRST_GAME_ID)));

    when(gameStatsDao.findByGameId(game.getId())).thenReturn(gameStats);
    when(userStatsDao.findByIdUserStats(FIRST_USER_ID)).thenReturn(new ArrayList<>());

    UserStats result = userStatsService.updateForGame(game);

    assertNull(result);
  }

  @Test
  void shouldRemove() {

    UserStats userStats = new UserStats();
    when(userStatsDao.findById(USER_STATS_ID)).thenReturn(Optional.of(userStats));

    userStatsService.removeByGameStatsId(USER_STATS_ID);

    verify(userStatsDao, times(1)).delete(userStats);
  }

  @Test
  void shouldThrowWhenRemoveStatsMissing() {

    when(userStatsDao.findById(USER_STATS_ID)).thenReturn(Optional.empty());

    EntityNotFoundException exception =
        assertThrows(
            EntityNotFoundException.class,
            () -> userStatsService.removeByGameStatsId(USER_STATS_ID));

    assertEquals(NOT_FOUND_MESSAGE, exception.getMessage());
  }

  private UserStats updateWithFullyUncoveredWord(int wrongTries) {

    HangmanGame game =
        game(FIRST_GAME_ID, WORD, new char[] {LETTER_W, LETTER_O, LETTER_R, LETTER_D});

    HangmanGameStats gameStats = new HangmanGameStats();
    gameStats.setWrongTries(wrongTries);

    UserStats candidate = new UserStats();
    candidate.setScore(UNSCORED);
    candidate.setWord(WORD);

    game.setUsers(Set.of(gameUser(FIRST_USER_ID, FIRST_GAME_ID)));

    when(gameStatsDao.findByGameId(FIRST_GAME_ID)).thenReturn(gameStats);
    when(userStatsDao.findByIdUserStats(FIRST_USER_ID)).thenReturn(List.of(candidate));

    return userStatsService.updateForGame(game);
  }

  private HangmanGame game(String gameId, String currentWord, char[] hiddenWord) {

    HangmanGame game = new HangmanGame();
    game.setId(gameId);
    game.setCurrentWord(currentWord);
    game.setHiddenWord(hiddenWord);

    return game;
  }

  private HangmanGameUser gameUser(String userId, String gameId) {

    HangmanGameUserId gameUserId = new HangmanGameUserId();
    gameUserId.setUserId(userId);
    gameUserId.setGameId(gameId);

    HangmanGameUser gameUser = new HangmanGameUser();
    gameUser.setHangmanGameUserId(gameUserId);

    return gameUser;
  }

  private User user(String username, String email, String password, String userId) {

    User user = new User(username, email, password);
    user.setUserId(userId);

    return user;
  }
}
