package com.platform.hangman.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.CreateHangmanGameCommand;
import com.platform.hangman.dto.HangmanGameResponse;
import com.platform.hangman.dto.SubmitMoveCommand;
import com.platform.hangman.dto.User;
import com.platform.hangman.kafka.GameRecordProducerService;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameStats;
import com.platform.hangman.model.UserStats;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gamestats.GameStatsService;
import com.platform.hangman.service.rank.RankService;
import com.platform.hangman.service.userstats.UserStatsService;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.UserServiceException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

class HangmanGameControllerTest {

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

  private static final int EXPECTED_RUNNING_GAMES = 2;

  @Mock private HangmanGameService gameService;

  @Mock private UserStatsService userStatsService;

  @Mock private UserServiceClient userServiceClient;

  @Mock private GameStatsService gameStatsService;

  @Mock private RankService rankService;

  @Mock private GameRecordProducerService gameRecordProducerService;

  private HangmanGameController controller;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    controller =
        new HangmanGameController(
            gameService,
            userStatsService,
            userServiceClient,
            gameStatsService,
            rankService,
            gameRecordProducerService);
  }

  @Test
  void shouldGetGameAsResponseDto() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCharacters(Set.of());
    game.setUsers(Set.of());
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    ResponseEntity<HangmanGameResponse> response = controller.getGame(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(GAME_ID, response.getBody().id());
  }

  @Test
  void shouldSubmitMoveWithoutFinishingTheWord() {

    HangmanGame game = new HangmanGame();
    when(gameService.getGame(GAME_ID)).thenReturn(game);
    when(gameService.resultWord(GAME_ID)).thenReturn(null);

    ResponseEntity<Void> response = controller.submitMove(GAME_ID, new SubmitMoveCommand(LETTER));

    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    verify(gameService).enterCharacter(GAME_ID, LETTER);
    verifyNoInteractions(gameStatsService, userStatsService, rankService);
  }

  @Test
  void shouldSubmitMoveAndUpdateStatsWhenTheWordIsFinished() {

    HangmanGame game = new HangmanGame();
    when(gameService.getGame(GAME_ID)).thenReturn(game);
    when(gameService.resultWord(GAME_ID)).thenReturn(WORD_SOLVED);

    HangmanGameStats gameStats = new HangmanGameStats();
    when(gameStatsService.updateGameStats(GAME_ID)).thenReturn(gameStats);

    UserStats userStats = new UserStats();
    when(userStatsService.update(game)).thenReturn(userStats);

    controller.submitMove(GAME_ID, new SubmitMoveCommand(LETTER));

    verify(gameService).enterCharacter(GAME_ID, LETTER);
    verify(rankService).saveRank(userStats, gameStats);
  }

  @Test
  void shouldCreateGameAndSaveStatsWhenTheUserIsResolved() {

    User user = new User(USERNAME, EMAIL, PASSWORD);
    when(userServiceClient.findByUsername(USERNAME)).thenReturn(user);

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);
    game.setCurrentWord(WORD);
    when(gameService.createGame(user)).thenReturn(game);

    ResponseEntity<String> response = controller.createGame(new CreateHangmanGameCommand(USERNAME));

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(GAME_ID, response.getBody());
    assertEquals(
        HangmanGameController.GAMES_BASE_PATH + "/" + GAME_ID,
        response.getHeaders().getLocation().toString());
    verify(userStatsService).save(user, WORD);
    verify(gameStatsService).saveGameStats(game);
    // GAME-08: the creation event is published on success.
    verify(gameRecordProducerService)
        .sendGameRecord(HangmanGameController.CREATE_GAME_ENDPOINT, GameMode.SINGLEPLAYER);
  }

  @Test
  void shouldThrowNotFoundAndPublishNothingWhenTheUserIsMissing() {

    when(userServiceClient.findByUsername(USERNAME))
        .thenThrow(
            new HttpStatusCodeException(HttpStatus.NOT_FOUND) {
              @Override
              public String getResponseBodyAsString() {
                return "";
              }
            });

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> controller.createGame(new CreateHangmanGameCommand(USERNAME)));

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    verifyNoInteractions(
        gameRecordProducerService, gameService, userStatsService, gameStatsService);
  }

  @Test
  void shouldRaiseUserServiceExceptionWhenTheUserLookupFails() {

    when(userServiceClient.findByUsername(USERNAME))
        .thenThrow(new RestClientException(USER_SERVICE_ERROR));

    assertThrows(
        UserServiceException.class,
        () -> controller.createGame(new CreateHangmanGameCommand(USERNAME)));
  }

  @Test
  void shouldListGamesAsResponseDtos() {

    HangmanGame firstGame = new HangmanGame();
    firstGame.setId(FIRST_GAME_ID);
    firstGame.setCharacters(Set.of());
    firstGame.setUsers(Set.of());

    HangmanGame secondGame = new HangmanGame();
    secondGame.setId(SECOND_GAME_ID);
    secondGame.setCharacters(Set.of());
    secondGame.setUsers(Set.of());

    when(gameService.getRunningGame()).thenReturn(List.of(firstGame, secondGame));

    ResponseEntity<List<HangmanGameResponse>> response = controller.listGames(1, 20);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(EXPECTED_RUNNING_GAMES, response.getBody().size());
    assertEquals(FIRST_GAME_ID, response.getBody().get(0).id());
  }

  @Test
  void shouldListMoves() {

    List<String> letters = List.of(LETTER);
    when(gameService.getusedLettersArray(GAME_ID)).thenReturn(letters);

    ResponseEntity<List<String>> response = controller.listMoves(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(letters, response.getBody());
    verify(gameService, never()).getUsedLetters(GAME_ID);
  }

  @Test
  void shouldGetAlphabet() {

    List<Character> alphabet = List.of('b', 'c');
    when(gameService.getUnusedCharacters(GAME_ID)).thenReturn(alphabet);

    ResponseEntity<List<Character>> response = controller.getAlphabet(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(alphabet, response.getBody());
  }

  @Test
  void shouldGetGameStats() {

    HangmanGameStats stats = new HangmanGameStats();
    stats.setId("stats-id");
    stats.setWordFound(true);
    stats.setWrongTries(2);
    stats.setGameId(GAME_ID);
    when(gameStatsService.getGameStats(GAME_ID)).thenReturn(stats);

    ResponseEntity<HangmanGameResponse.HangmanGameStatsResponse> response =
        controller.getGameStats(GAME_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals("stats-id", response.getBody().id());
    assertEquals(GAME_ID, response.getBody().gameId());
  }
}
