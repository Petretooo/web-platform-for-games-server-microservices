package hangman.service.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hangman.client.UserServiceClient;
import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomResultsDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameRoom;
import hangman.model.HangmanGameStats;
import hangman.model.UserStats;
import hangman.service.game.HangmanGameService;
import hangman.service.gameroom.HangmanGameRoomService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.rank.RankService;
import hangman.service.userstats.UserStatsService;
import hangman.util.GameStatus;
import hangman.util.UserServiceException;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class HangmanMultiplayerServiceImplTest {

  private static final String GAME_ROOM_ID = "gameRoomId";

  private static final String USER_ID = "userId";
  private static final String USER_NAME = "user";
  private static final String USER_EMAIL = "userEmail";
  private static final String USER_PASSWORD = "userPassword";

  private static final String COMPETITOR_ID = "competitorId";
  private static final String OTHER_USER_ID = "otherUserId";

  private static final String GAME_ID = "gameId";
  private static final String COMPETITOR_GAME_ID = "competitorGameId";

  private static final String DRAW_USER_GAME_ID = "draw-user-game";
  private static final String DRAW_COMPETITOR_GAME_ID = "draw-competitor-game";
  private static final String WIN_USER_GAME_ID = "win-user-game";
  private static final String WIN_COMPETITOR_GAME_ID = "win-competitor-game";
  private static final String OUT_USER_GAME_ID = "out-user-game";
  private static final String OUT_COMPETITOR_GAME_ID = "out-competitor-game";

  private static final String CURRENT_WORD = "Word";
  private static final String LOWERCASE_WORD = "word";

  private static final String LETTER_A = "A";
  private static final String USER_SERVICE_FAILURE = "user service failure";

  private static final char LETTER_W = 'w';
  private static final char LETTER_O = 'o';
  private static final char LETTER_R = 'r';
  private static final char LETTER_D = 'd';
  private static final char HIDDEN_CHAR = '_';

  private static final int NO_TRIES = 0;
  private static final int TWO_TRIES = 2;
  private static final int THREE_TRIES = 3;
  private static final int FOUR_TRIES = 4;

  @Mock private UserStatsService userStatsService;

  @Mock private HangmanGameService gameService;

  @Mock private HangmanGameRoomService gameRoomService;

  @Mock private GameStatsService gameStatsService;

  @Mock private RankService rankService;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private HangmanMultiplayerServiceImpl hangmanMultiplayerService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldCheckGameRoomIsDraw() {

    RoomUserDto userDto = roomUserDto(USER_ID, drawUserGame());
    RoomUserDto competitorDto = roomUserDto(COMPETITOR_ID, drawCompetitorGame());

    GameRoomInfoDto infoDto = infoDtoWith(userDto, competitorDto);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getGameRoom(GAME_ROOM_ID)).thenReturn(activeRoom());
    when(gameStatsService.updateGameStatsBuStatus(anyString(), any()))
        .thenReturn(new HangmanGameStats());
    when(userStatsService.update(any())).thenReturn(new UserStats());

    // resultGame re-reads both games from the DB instead of trusting the client-relayed
    // payload; stub the DB lookups with the same fixtures.
    when(gameService.getGame(DRAW_USER_GAME_ID)).thenReturn(userDto.getGameInfo());
    when(gameService.getGame(DRAW_COMPETITOR_GAME_ID)).thenReturn(competitorDto.getGameInfo());

    GameRoomResultsDto result = hangmanMultiplayerService.checkGameRoom(infoDto, roomTryDto);

    assertNotNull(result);
    assertTrue(result.isDraw());
  }

  @Test
  void shouldCheckGameRoomUserHasWinner() {

    HangmanGame userGame = game(WIN_USER_GAME_ID, TWO_TRIES, solvedHiddenWord(), LOWERCASE_WORD);
    HangmanGame competitorGame =
        game(WIN_COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    RoomUserDto userDto = roomUserDto(USER_ID, userGame);
    RoomUserDto competitorDto = roomUserDto(COMPETITOR_ID, competitorGame);

    GameRoomInfoDto infoDto = infoDtoWith(userDto, competitorDto);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getGameRoom(GAME_ROOM_ID)).thenReturn(activeRoom());
    when(gameStatsService.updateGameStatsBuStatus(anyString(), any()))
        .thenReturn(new HangmanGameStats());
    when(userStatsService.update(any())).thenReturn(new UserStats());

    // resultGame re-reads both games from the DB instead of trusting the client-relayed
    // payload; stub the DB lookups with the same fixtures.
    when(gameService.getGame(WIN_USER_GAME_ID)).thenReturn(userGame);
    when(gameService.getGame(WIN_COMPETITOR_GAME_ID)).thenReturn(competitorGame);

    GameRoomResultsDto result = hangmanMultiplayerService.checkGameRoom(infoDto, roomTryDto);

    assertNotNull(result);
    assertEquals(USER_ID, result.getWinnerId());
    assertEquals(COMPETITOR_ID, result.getLoserId());
  }

  @Test
  void shouldCheckGameRoomUserOutOfTriesCompetitorWins() {

    HangmanGame userGame = game(OUT_USER_GAME_ID, NO_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(OUT_COMPETITOR_GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    RoomUserDto userDto = roomUserDto(USER_ID, userGame);
    RoomUserDto competitorDto = roomUserDto(COMPETITOR_ID, competitorGame);

    GameRoomInfoDto infoDto = infoDtoWith(userDto, competitorDto);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    HangmanGameRoom room = new HangmanGameRoom();
    room.setActive(true);

    when(gameRoomService.getGameRoom(GAME_ROOM_ID)).thenReturn(room);
    when(gameService.getGame(OUT_USER_GAME_ID)).thenReturn(userGame);
    when(gameService.getGame(OUT_COMPETITOR_GAME_ID)).thenReturn(competitorGame);
    when(gameStatsService.updateGameStatsBuStatus(anyString(), any()))
        .thenReturn(new HangmanGameStats());
    when(userStatsService.update(any())).thenReturn(new UserStats());

    GameRoomResultsDto result = hangmanMultiplayerService.checkGameRoom(infoDto, roomTryDto);

    // The competitor is declared winner, both stats are saved and the room is deactivated.
    assertNotNull(result);
    assertEquals(COMPETITOR_ID, result.getWinnerId());
    assertEquals(USER_ID, result.getLoserId());
    assertEquals(USER_ID, result.getUserOutOfTriesId());
    assertFalse(room.isActive());
    verify(gameStatsService).updateGameStatsBuStatus(OUT_USER_GAME_ID, GameStatus.LOST);
    verify(gameStatsService).updateGameStatsBuStatus(OUT_COMPETITOR_GAME_ID, GameStatus.WON);
  }

  @Test
  void shouldReturnNullWhenPayloadMissing() {

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, ongoingGame()), roomUserDto(COMPETITOR_ID, ongoingGame()));
    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    assertNull(hangmanMultiplayerService.checkGameRoom(null, roomTryDto));
    assertNull(hangmanMultiplayerService.checkGameRoom(infoDto, null));
  }

  @Test
  void shouldReturnNullWhenPlayerMissing() {

    GameRoomInfoDto infoDto = infoDtoWith(roomUserDto(USER_ID, ongoingGame()), null);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    GameRoomResultsDto result = hangmanMultiplayerService.checkGameRoom(infoDto, roomTryDto);

    assertNull(result);
  }

  @Test
  void shouldReturnNullWhenNoResultYet() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getGameRoom(GAME_ROOM_ID)).thenReturn(activeRoom());
    when(gameService.getGame(GAME_ID)).thenReturn(userGame);
    when(gameService.getGame(COMPETITOR_GAME_ID)).thenReturn(competitorGame);

    GameRoomResultsDto result = hangmanMultiplayerService.checkGameRoom(infoDto, roomTryDto);

    assertNull(result);
  }

  @Test
  void shouldMakeTry() {

    HangmanGame game = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, game), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);

    User user = user(USER_NAME, USER_EMAIL, USER_PASSWORD, USER_ID);

    when(gameRoomService.getGameRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(gameRoomService.getGameRoom(GAME_ROOM_ID)).thenReturn(activeRoom());
    when(userServiceClient.findById(USER_ID)).thenReturn(user);
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    GameRoomInfoDto result = hangmanMultiplayerService.makeTry(GAME_ROOM_ID, message);

    assertEquals(infoDto, result);
    verify(gameService).enterCharacter(GAME_ID, LETTER_A);
  }

  @Test
  void shouldThrowWhenMakeTryPlayerNotInRoom() {

    HangmanGame firstGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame secondGame =
        game(COMPETITOR_GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    // The room filter in makeTry has no null guard, so both slots must be filled;
    // neither player matches the sender, so findFirst().get() raises.
    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(COMPETITOR_ID, firstGame), roomUserDto(OTHER_USER_ID, secondGame));

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);

    User user = user(USER_NAME, USER_EMAIL, USER_PASSWORD, USER_ID);

    when(gameRoomService.getGameRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(userServiceClient.findById(USER_ID)).thenReturn(user);

    assertThrows(
        NoSuchElementException.class,
        () -> hangmanMultiplayerService.makeTry(GAME_ROOM_ID, message));
  }

  @Test
  void shouldThrowUserServiceExceptionWhenUserFetchFails() {

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);

    when(gameRoomService.getGameRoomInfo(GAME_ROOM_ID)).thenReturn(null);
    when(userServiceClient.findById(anyString()))
        .thenThrow(new RuntimeException(USER_SERVICE_FAILURE));

    UserServiceException exception =
        assertThrows(
            UserServiceException.class,
            () -> hangmanMultiplayerService.makeTry(GAME_ROOM_ID, message));

    assertEquals(USER_SERVICE_FAILURE, exception.getMessage());
  }

  @Test
  void shouldReturnNullAndNotSaveStatsWhenRoomInactive() {

    RoomUserDto userDto = roomUserDto(USER_ID, drawUserGame());
    RoomUserDto competitorDto = roomUserDto(COMPETITOR_ID, drawCompetitorGame());

    GameRoomInfoDto infoDto = infoDtoWith(userDto, competitorDto);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    HangmanGameRoom inactiveRoom = new HangmanGameRoom(); // active defaults to false
    when(gameRoomService.getGameRoom(GAME_ROOM_ID)).thenReturn(inactiveRoom);

    GameRoomResultsDto result = hangmanMultiplayerService.checkGameRoom(infoDto, roomTryDto);

    assertNull(result);
    verify(gameStatsService, org.mockito.Mockito.never())
        .updateGameStatsBuStatus(anyString(), any());
  }

  private HangmanGameRoom activeRoom() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setActive(true);
    return room;
  }

  private HangmanGame drawUserGame() {

    return game(DRAW_USER_GAME_ID, NO_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
  }

  private HangmanGame drawCompetitorGame() {

    return game(DRAW_COMPETITOR_GAME_ID, NO_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
  }

  private HangmanGame ongoingGame() {

    return game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
  }

  private HangmanGame game(String gameId, int numberTries, char[] hiddenWord, String currentWord) {

    HangmanGame game = new HangmanGame();
    game.setId(gameId);
    game.setNumberTries(numberTries);
    game.setHiddenWord(hiddenWord);
    game.setCurrentWord(currentWord);

    return game;
  }

  private RoomUserDto roomUserDto(String userId, HangmanGame game) {

    RoomUserDto userDto = new RoomUserDto();
    userDto.setUserId(userId);
    userDto.setGameInfo(game);

    return userDto;
  }

  private GameRoomInfoDto infoDtoWith(RoomUserDto firstUser, RoomUserDto secondUser) {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    infoDto.setGameRoomId(GAME_ROOM_ID);
    infoDto.setFirstUser(firstUser);
    infoDto.setSecondUser(secondUser);

    return infoDto;
  }

  private char[] unsolvedHiddenWord() {

    return new char[] {LETTER_W, HIDDEN_CHAR, LETTER_R, LETTER_D};
  }

  private char[] solvedHiddenWord() {

    return new char[] {LETTER_W, LETTER_O, LETTER_R, LETTER_D};
  }

  private User user(String username, String email, String password, String userId) {

    User user = new User(username, email, password);
    user.setUserId(userId);

    return user;
  }
}
