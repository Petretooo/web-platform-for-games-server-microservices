package com.platform.hangman.service.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomResultDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.User;
import com.platform.hangman.model.AcceptedMove;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.repository.acceptedmove.AcceptedMoveRepository;
import com.platform.hangman.service.completion.GameCompletionService;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gameroom.HangmanGameRoomService;
import com.platform.hangman.util.GameStatus;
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

  @Mock private HangmanGameService gameService;

  @Mock private HangmanGameRoomService gameRoomService;

  @Mock private GameCompletionService gameCompletionService;

  @Mock private UserServiceClient userServiceClient;

  @Mock private AcceptedMoveRepository acceptedMoveRepository;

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

    // GAME-07: resultGame resolves both games from the room entity, not the
    // client-relayed game ids.
    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(
            roomWithPlayers(
                USER_ID, userDto.getGameInfo(), COMPETITOR_ID, competitorDto.getGameInfo()));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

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

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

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

    HangmanGameRoom room = roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame);

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID)).thenReturn(room);

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    // The competitor is declared winner, both stats are saved and the room is deactivated.
    assertNotNull(result);
    assertEquals(COMPETITOR_ID, result.getWinnerId());
    assertEquals(USER_ID, result.getLoserId());
    assertEquals(USER_ID, result.getUserOutOfTriesId());
    assertFalse(room.isActive());
    verify(gameCompletionService).completeGame(OUT_USER_GAME_ID, GameStatus.LOST);
    verify(gameCompletionService).completeGame(OUT_COMPETITOR_GAME_ID, GameStatus.WON);
  }

  @Test
  void shouldReturnNullWhenPayloadMissing() {

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, ongoingGame()), roomUserDto(COMPETITOR_ID, ongoingGame()));
    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    assertNull(hangmanMultiplayerService.validateTry(null, roomTryDto));
    assertNull(hangmanMultiplayerService.validateTry(infoDto, null));
  }

  @Test
  void shouldReturnNullWhenPlayerMissing() {

    GameRoomInfoDto infoDto = infoDtoWith(roomUserDto(USER_ID, ongoingGame()), null);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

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

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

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

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, game, COMPETITOR_ID, competitorGame));
    when(userServiceClient.findById(USER_ID)).thenReturn(user);

    GameRoomInfoDto result = hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message);

    assertEquals(infoDto, result);
    verify(gameService).submitLetter(GAME_ID, LETTER_A);
  }

  @Test
  void shouldRejectMakeTryWhenPlayerNotInRoom() {

    HangmanGame firstGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame secondGame =
        game(COMPETITOR_GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    // Neither slot matches the sender: controlled rejection, no exception.
    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(COMPETITOR_ID, firstGame), roomUserDto(OTHER_USER_ID, secondGame));

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);

    User user = user(USER_NAME, USER_EMAIL, USER_PASSWORD, USER_ID);

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(COMPETITOR_ID, firstGame, OTHER_USER_ID, secondGame));
    when(userServiceClient.findById(USER_ID)).thenReturn(user);

    GameRoomInfoDto result = hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message);

    assertEquals(infoDto, result);
    verify(gameService, org.mockito.Mockito.never()).submitLetter(any(), any());
  }

  @Test
  void shouldRejectMakeTryWhenRoomMissing() {

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(null);

    assertNull(hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message));
    verify(gameService, org.mockito.Mockito.never()).submitLetter(any(), any());
  }

  @Test
  void shouldRejectDeterministicallyAndNotSaveStatsWhenRoomInactive() {

    RoomUserDto userDto = roomUserDto(USER_ID, drawUserGame());
    RoomUserDto competitorDto = roomUserDto(COMPETITOR_ID, drawCompetitorGame());

    GameRoomInfoDto infoDto = infoDtoWith(userDto, competitorDto);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    HangmanGameRoom inactiveRoom = new HangmanGameRoom(); // active defaults to false
    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID)).thenReturn(inactiveRoom);

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    // GAME-03: deterministic rejection (tryAgain, no outcome), not a silent null.
    assertNotNull(result);
    assertTrue(result.isTryAgain());
    assertFalse(result.isDraw());
    assertNull(result.getWinnerId());
    assertNull(result.getLoserId());
    verify(gameCompletionService, org.mockito.Mockito.never()).completeGame(anyString(), any());
  }

  @Test
  void shouldDeclareCompetitorWinnerWhenOnlyCompetitorSolvedWord() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, solvedHiddenWord(), LOWERCASE_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    assertNotNull(result);
    assertEquals(COMPETITOR_ID, result.getWinnerId());
    assertEquals(USER_ID, result.getLoserId());
    assertFalse(result.isTryAgain());
  }

  @Test
  void shouldDrawWhenBothPlayersSolvedWord() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, solvedHiddenWord(), LOWERCASE_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, solvedHiddenWord(), LOWERCASE_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    assertNotNull(result);
    assertTrue(result.isDraw());
    assertNull(result.getWinnerId());
  }

  @Test
  void shouldPreferSolvedWordOverOutOfTries() {

    HangmanGame userGame = game(GAME_ID, NO_TRIES, solvedHiddenWord(), LOWERCASE_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    assertNotNull(result);
    assertEquals(USER_ID, result.getWinnerId());
    assertEquals(COMPETITOR_ID, result.getLoserId());
    assertNull(result.getUserOutOfTriesId());
  }

  @Test
  void shouldDeclareSenderWinnerWhenOnlyCompetitorOutOfTries() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, NO_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame));

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    assertNotNull(result);
    assertEquals(USER_ID, result.getWinnerId());
    assertEquals(COMPETITOR_ID, result.getLoserId());
    assertEquals(COMPETITOR_ID, result.getUserOutOfTriesId());
  }

  private HangmanGameRoom activeRoom() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setActive(true);
    return room;
  }

  private HangmanGameRoom roomWithPlayers(
      String firstUserId, HangmanGame firstGame, String secondUserId, HangmanGame secondGame) {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setActive(true);
    room.setFirstUserId(firstUserId);
    room.setFirstUserGame(firstGame);
    room.setSecondUserId(secondUserId);
    room.setSecondUserGame(secondGame);
    return room;
  }

  @Test
  void shouldNotApplyTryForForeignPlayer() {

    HangmanGame game = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, game), roomUserDto(COMPETITOR_ID, competitorGame));

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId("intruder");
    message.setMessage(LETTER_A);

    User intruder = user("intruder", "intruder@example.com", USER_PASSWORD, "intruder");

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID))
        .thenReturn(roomWithPlayers(USER_ID, game, COMPETITOR_ID, competitorGame));
    when(userServiceClient.findById("intruder")).thenReturn(intruder);

    GameRoomInfoDto result = hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message);

    assertEquals(infoDto, result);
    verify(gameService, org.mockito.Mockito.never()).submitLetter(any(), any());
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

  @Test
  void shouldReturnStoredSnapshotForDuplicateMoveId() throws Exception {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));
    infoDto.setGameVersion(3);

    GameRoomInfoDto storedSnapshot =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));
    storedSnapshot.setGameVersion(3);

    AcceptedMove stored = new AcceptedMove();
    stored.setGameRoomId(GAME_ROOM_ID);
    stored.setMoveId("try-1");
    stored.setResultJson(
        new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(storedSnapshot));
    stored.setResultingVersion(3);

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(acceptedMoveRepository.findByGameRoomIdAndMoveId(GAME_ROOM_ID, "try-1"))
        .thenReturn(java.util.Optional.of(stored));

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);
    message.setMoveId("try-1");
    message.setExpectedVersion(2L); // stale, but the duplicate wins

    GameRoomInfoDto result = hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message);

    assertEquals(3L, result.getGameVersion());
    verify(gameService, org.mockito.Mockito.never()).submitLetter(any(), any());
  }

  @Test
  void shouldRejectStaleExpectedVersionWithCurrentSnapshot() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));
    infoDto.setGameVersion(5);

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);
    message.setExpectedVersion(2L);

    GameRoomInfoDto result = hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message);

    assertEquals(infoDto, result);
    assertEquals(5L, result.getGameVersion()); // resync metadata
    verify(gameService, org.mockito.Mockito.never()).submitLetter(any(), any());
  }

  @Test
  void shouldBumpRoomVersionAndPersistAcceptedTry() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, FOUR_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));
    infoDto.setGameVersion(2);

    HangmanGameRoom room = roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame);
    room.setVersion(2);

    when(gameRoomService.getRoomInfo(GAME_ROOM_ID)).thenReturn(infoDto);
    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(USER_ID))
        .thenReturn(user(USER_NAME, USER_EMAIL, USER_PASSWORD, USER_ID));

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(USER_ID);
    message.setMessage(LETTER_A);
    message.setMoveId("try-2");
    message.setExpectedVersion(2L);

    GameRoomInfoDto result = hangmanMultiplayerService.recordTry(GAME_ROOM_ID, message);

    assertEquals(3L, room.getVersion());
    assertEquals(3L, result.getGameVersion());
    verify(gameService).submitLetter(GAME_ID, LETTER_A);
    verify(acceptedMoveRepository).save(any(AcceptedMove.class));
  }

  @Test
  void shouldStampDecidedResultWithVersionAndMoveId() {

    HangmanGame userGame = game(GAME_ID, THREE_TRIES, unsolvedHiddenWord(), CURRENT_WORD);
    HangmanGame competitorGame =
        game(COMPETITOR_GAME_ID, NO_TRIES, unsolvedHiddenWord(), CURRENT_WORD);

    GameRoomInfoDto infoDto =
        infoDtoWith(roomUserDto(USER_ID, userGame), roomUserDto(COMPETITOR_ID, competitorGame));

    HangmanGameRoom room = roomWithPlayers(USER_ID, userGame, COMPETITOR_ID, competitorGame);
    room.setVersion(7);

    when(gameRoomService.getRoomForUpdate(GAME_ROOM_ID)).thenReturn(room);

    GameRoomTryDto roomTryDto = new GameRoomTryDto();
    roomTryDto.setUserId(USER_ID);
    roomTryDto.setMoveId("try-3");
    roomTryDto.setExpectedVersion(7L);

    GameRoomResultDto result = hangmanMultiplayerService.validateTry(infoDto, roomTryDto);

    assertNotNull(result);
    assertEquals(7L, result.getGameVersion());
    assertEquals("try-3", result.getMoveId());
  }
}
