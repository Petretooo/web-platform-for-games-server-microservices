package hangman.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import hangman.dto.User;
import hangman.kafka.GameRecordProducerService;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameStats;
import hangman.model.UserStats;
import hangman.service.game.HangmanGameService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.rank.RankService;
import hangman.service.userstats.UserStatsService;
import hangman.util.GameMode;
import hangman.util.UserServiceException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Unit tests for {@link HangmanGameApi}: every handler delegates to the game, stats, rank or
 * user-stats service and attaches the self-link; the creation handler saves the stats only when the
 * user could be resolved, and publishes the record in the opposite branch (the preserved quirk).
 */
class HangmanGameApiTest {

  private static final String GAME_ID = "game-id";

  private static final String FIRST_GAME_ID = "first-game-id";

  private static final String SECOND_GAME_ID = "second-game-id";

  private static final String USERNAME = "player";

  private static final String EMAIL = "player@example.com";

  private static final String PASSWORD = "password";

  private static final String WORD = "hangman";

  private static final String LETTER = "a";

  private static final String WORD_SOLVED = "win";

  private static final String USER_SERVICE_ERROR = "user service unavailable";

  private static final String SELF_LINK_REL = "self";

  private static final int EXPECTED_RUNNING_GAMES = 2;

  @Mock private HangmanGameService gameService;

  @Mock private UserStatsService userStatsService;

  @Mock private RestTemplate restTemplate;

  @Mock private GameStatsService gameStatsService;

  @Mock private RankService rankService;

  @Mock private GameRecordProducerService gameRecordProducerService;

  private HangmanGameApi hangmanGameApi;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    hangmanGameApi =
        new HangmanGameApi(
            gameService,
            userStatsService,
            restTemplate,
            gameStatsService,
            rankService,
            gameRecordProducerService);
  }

  @Test
  void shouldGetGameWithSelfLink() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    ResponseEntity<HangmanGame> response = hangmanGameApi.getGame(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(game, response.getBody());

    String expectedHref = String.format(HangmanGameApi.URL_GAME_SELF_REF, GAME_ID);
    Optional<Link> selfLink = game.getLink(SELF_LINK_REL);
    assertTrue(selfLink.isPresent());
    assertEquals(expectedHref, selfLink.get().getHref());
  }

  @Test
  void shouldMakeTryWithoutFinishingTheWord() {

    HangmanGame game = new HangmanGame();
    when(gameService.getGame(GAME_ID)).thenReturn(game);
    when(gameService.resultWord(GAME_ID)).thenReturn(null);

    hangmanGameApi.makeTry(GAME_ID, LETTER);

    verify(gameService).enterCharacter(GAME_ID, LETTER);
    verifyNoInteractions(gameStatsService, userStatsService, rankService);
  }

  @Test
  void shouldMakeTryAndUpdateStatsWhenTheWordIsFinished() {

    HangmanGame game = new HangmanGame();
    when(gameService.getGame(GAME_ID)).thenReturn(game);
    when(gameService.resultWord(GAME_ID)).thenReturn(WORD_SOLVED);

    HangmanGameStats gameStats = new HangmanGameStats();
    when(gameStatsService.updateGameStats(GAME_ID)).thenReturn(gameStats);

    UserStats userStats = new UserStats();
    when(userStatsService.update(game)).thenReturn(userStats);

    hangmanGameApi.makeTry(GAME_ID, LETTER);

    verify(gameService).enterCharacter(GAME_ID, LETTER);
    verify(rankService).saveRank(userStats, gameStats);
  }

  @Test
  void shouldCreateGameAndSaveStatsWhenTheUserIsResolved() {

    User user = new User(USERNAME, EMAIL, PASSWORD);
    when(restTemplate.getForObject(HangmanGameApi.USER_SERVICE_URL, User.class, USERNAME))
        .thenReturn(user);

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCurrentWord(WORD);
    when(gameService.createGame(user)).thenReturn(game);

    ResponseEntity<String> response = hangmanGameApi.createGame(USERNAME);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(GAME_ID, response.getBody());
    verify(userStatsService).save(user, WORD);
    verify(gameStatsService).saveGameStats(game);
    verifyNoInteractions(gameRecordProducerService);
  }

  @Test
  void shouldPublishRecordAndReturnNullWhenTheUserIsNotResolved() {

    when(restTemplate.getForObject(HangmanGameApi.USER_SERVICE_URL, User.class, USERNAME))
        .thenReturn(null);

    ResponseEntity<String> response = hangmanGameApi.createGame(USERNAME);

    assertNull(response);
    verify(gameRecordProducerService)
        .sendGameRecord(HangmanGameApi.CREATE_GAME_ENDPOINT, GameMode.SINGLEPLAYER);
    verifyNoInteractions(gameService, userStatsService, gameStatsService);
  }

  @Test
  void shouldRaiseUserServiceExceptionWhenTheUserLookupFails() {

    when(restTemplate.getForObject(HangmanGameApi.USER_SERVICE_URL, User.class, USERNAME))
        .thenThrow(new RestClientException(USER_SERVICE_ERROR));

    assertThrows(UserServiceException.class, () -> hangmanGameApi.createGame(USERNAME));
  }

  @Test
  void shouldGetRunningGamesWithSelfLinks() {

    HangmanGame firstGame = new HangmanGame();
    firstGame.setId(FIRST_GAME_ID);

    HangmanGame secondGame = new HangmanGame();
    secondGame.setId(SECOND_GAME_ID);

    when(gameService.getRunningGame()).thenReturn(List.of(firstGame, secondGame));

    ResponseEntity<List<HangmanGame>> response = hangmanGameApi.getRunningGames();

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(EXPECTED_RUNNING_GAMES, response.getBody().size());

    String expectedFirstHref = String.format(HangmanGameApi.URL_GAME_SELF_REF, FIRST_GAME_ID);
    Optional<Link> firstSelfLink = firstGame.getLink(SELF_LINK_REL);
    assertTrue(firstSelfLink.isPresent());
    assertEquals(expectedFirstHref, firstSelfLink.get().getHref());

    String expectedSecondHref = String.format(HangmanGameApi.URL_GAME_SELF_REF, SECOND_GAME_ID);
    Optional<Link> secondSelfLink = secondGame.getLink(SELF_LINK_REL);
    assertTrue(secondSelfLink.isPresent());
    assertEquals(expectedSecondHref, secondSelfLink.get().getHref());
  }

  @Test
  void shouldGetGameUsedLetters() {

    List<String> letters = List.of(LETTER);
    when(gameService.getusedLettersArray(GAME_ID)).thenReturn(letters);

    ResponseEntity<List<String>> response = hangmanGameApi.getGameUsedLetters(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(letters, response.getBody());
    verify(gameService, never()).getUsedLetters(GAME_ID);
  }
}
