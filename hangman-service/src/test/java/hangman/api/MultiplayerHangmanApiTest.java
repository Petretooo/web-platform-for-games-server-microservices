package hangman.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import hangman.client.UserServiceClient;
import hangman.dto.GameRoomDto;
import hangman.dto.GameRoomHangmanDto;
import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomPlayerDto;
import hangman.dto.GameRoomResultsDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.GameRoomTryInfoDto;
import hangman.dto.HangmanGameResponse;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.kafka.GameRecordProducerService;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameRoom;
import hangman.service.game.HangmanGameService;
import hangman.service.gameroom.HangmanGameRoomService;
import hangman.service.multiplayer.HangmanMultiplayerService;
import hangman.util.GameMode;
import hangman.util.UserServiceException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.RestClientException;

/**
 * Unit tests for {@link MultiplayerHangmanApi}: every handler delegates to the room, multiplayer or
 * game service; the four player endpoints resolve the user through the user service and then find
 * the player slot inside the room; the creation handler publishes its record even for a null body.
 */
class MultiplayerHangmanApiTest {

  private static final String ROOM_ID = "room-id";

  private static final String ROOM_NAME = "room-name";

  private static final String GAME_ID = "game-id";

  private static final String USERNAME = "player";

  private static final String OTHER_USERNAME = "other-player";

  private static final String USER_ID = "user-id";

  private static final String OTHER_USER_ID = "other-user-id";

  private static final String EMAIL = "player@example.com";

  private static final String PASSWORD = "password";

  private static final String LETTER = "a";

  private static final String USER_SERVICE_ERROR = "user service unavailable";

  private static final int EXPECTED_ROOMS = 2;

  @Mock private HangmanGameRoomService gameRoomService;

  @Mock private HangmanGameService gameService;

  @Mock private HangmanMultiplayerService hangmanMultiplayerService;

  @Mock private UserServiceClient userServiceClient;

  @Mock private GameRecordProducerService gameRecordProducerService;

  private MultiplayerHangmanApi multiplayerHangmanApi;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    authenticateAs(USERNAME);
    multiplayerHangmanApi =
        new MultiplayerHangmanApi(
            gameRoomService,
            gameService,
            hangmanMultiplayerService,
            userServiceClient,
            gameRecordProducerService);
  }

  @Test
  void shouldGetAllGameRoom() {

    HangmanGameRoom firstRoom = new HangmanGameRoom();
    HangmanGameRoom secondRoom = new HangmanGameRoom();
    when(gameRoomService.getAllRooms()).thenReturn(List.of(firstRoom, secondRoom));

    GameRoomInfoDto firstInfo = new GameRoomInfoDto();
    GameRoomInfoDto secondInfo = new GameRoomInfoDto();
    when(gameRoomService.mapGameRoomToDto(firstRoom)).thenReturn(firstInfo);
    when(gameRoomService.mapGameRoomToDto(secondRoom)).thenReturn(secondInfo);

    ResponseEntity<List<GameRoomInfoDto>> response = multiplayerHangmanApi.getAllGameRoom(1, 20);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(EXPECTED_ROOMS, response.getBody().size());
    assertEquals(List.of(firstInfo, secondInfo), response.getBody());
  }

  @Test
  void shouldGetGameRoom() {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = multiplayerHangmanApi.getGameRoom(ROOM_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
  }

  @Test
  void shouldCreateGameRoomAndPublishRecord() {

    GameRoomHangmanDto dto = new GameRoomHangmanDto(ROOM_NAME, USER_ID);
    HangmanGameRoom room = new HangmanGameRoom();
    when(gameRoomService.createHangmanGameRoom(ROOM_NAME)).thenReturn(room);

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.mapGameRoomToDto(room)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = multiplayerHangmanApi.createGameRoomHangman(dto);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
    verify(gameRecordProducerService)
        .sendGameRecord(MultiplayerHangmanApi.CREATE_GAME_ROOM_ENDPOINT, GameMode.MULTIPLAYER);
  }

  @Test
  void shouldRejectNullBodyWithoutPublishingRecord() {

    ResponseEntity<GameRoomInfoDto> response = multiplayerHangmanApi.createGameRoomHangman(null);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    verify(gameRoomService, never()).createHangmanGameRoom(anyString());
    verify(gameRoomService, never()).mapGameRoomToDto(any());
    verifyNoInteractions(gameRecordProducerService);
  }

  @Test
  void shouldDeleteGameRoom() {

    multiplayerHangmanApi.deleteGameRoom(ROOM_ID);

    verify(gameRoomService).deleteGameRoom(ROOM_ID);
    verifyNoInteractions(gameService, hangmanMultiplayerService);
  }

  @Test
  void shouldGetGameByRoomForTheFirstUser() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    ResponseEntity<HangmanGameResponse> response =
        multiplayerHangmanApi.getGameByRoom(ROOM_ID, USERNAME);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    RoomUserDto firstPlayer = infoDto.getFirstUser();
    HangmanGame expectedGame = firstPlayer.getGameInfo();
    assertEquals(GAME_ID, response.getBody().id());
  }

  @Test
  void shouldGetGameUsedLettersForThePlayer() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    List<String> letters = List.of(LETTER);
    when(gameService.getusedLettersArray(GAME_ID)).thenReturn(letters);

    ResponseEntity<List<String>> response =
        multiplayerHangmanApi.getGameUsedLetters(ROOM_ID, USERNAME);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(letters, response.getBody());
  }

  @Test
  void shouldMakeTryForThePlayer() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    multiplayerHangmanApi.makeTry(ROOM_ID, USERNAME, LETTER);

    verify(gameService).enterCharacter(GAME_ID, LETTER);
  }

  @Test
  void shouldGetGameRoomAlphabetForThePlayer() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    List<Character> characters = List.of('a', 'b');
    when(gameService.getUnusedCharacters(GAME_ID)).thenReturn(characters);

    ResponseEntity<List<Character>> response =
        multiplayerHangmanApi.getGameRoomAlphabet(ROOM_ID, USERNAME);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(characters, response.getBody());
  }

  @Test
  void shouldJoinGameRoom() {

    GameRoomPlayerDto playerDto = new GameRoomPlayerDto();
    playerDto.setGameRoomId(ROOM_ID);
    playerDto.setUserId(USER_ID);

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = multiplayerHangmanApi.joinGameRoom(playerDto);

    verify(gameRoomService).joinGameRoom(playerDto);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
  }

  @Test
  void shouldLeaveGameRoom() {

    GameRoomPlayerDto playerDto = new GameRoomPlayerDto();
    playerDto.setGameRoomId(ROOM_ID);
    playerDto.setUserId(USER_ID);

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = multiplayerHangmanApi.leaveGameRoom(playerDto);

    verify(gameRoomService).leaveGameRoom(playerDto);
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
  }

  @Test
  void shouldCheckGameRoom() {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    GameRoomTryDto tryDto = new GameRoomTryDto();

    GameRoomDto gameRoomDto = new GameRoomDto();
    gameRoomDto.setGameRoomInfoDto(infoDto);
    gameRoomDto.setGameRoomTryDto(tryDto);

    GameRoomResultsDto resultsDto = new GameRoomResultsDto(true);
    when(hangmanMultiplayerService.checkGameRoom(infoDto, tryDto)).thenReturn(resultsDto);

    ResponseEntity<GameRoomResultsDto> response = multiplayerHangmanApi.checkGameRoom(gameRoomDto);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(resultsDto, response.getBody());
  }

  @Test
  void shouldMakeTryGame() {

    GameRoomTryDto tryDto = new GameRoomTryDto();

    GameRoomTryInfoDto tryInfoDto = new GameRoomTryInfoDto();
    tryInfoDto.setGameRoomId(ROOM_ID);
    tryInfoDto.setGameRoomTryDto(tryDto);

    GameRoomInfoDto updatedInfo = new GameRoomInfoDto();
    when(hangmanMultiplayerService.makeTry(ROOM_ID, tryDto)).thenReturn(updatedInfo);

    ResponseEntity<GameRoomInfoDto> response = multiplayerHangmanApi.makeTryGame(tryInfoDto);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(updatedInfo, response.getBody());
  }

  @Test
  void shouldRaiseUserServiceExceptionWhenTheUserLookupFails() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    when(userServiceClient.findByUsername(USERNAME))
        .thenThrow(new RestClientException(USER_SERVICE_ERROR));

    assertThrows(
        UserServiceException.class, () -> multiplayerHangmanApi.getGameByRoom(ROOM_ID, USERNAME));
  }

  @Test
  void shouldRejectForeignPlayerWithNotFound() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    // Resolved user is not a participant of this room.
    stubUserByName("intruder", "intruder-id");

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> multiplayerHangmanApi.getGameByRoom(ROOM_ID, "intruder"));

    // SEC-01: principal mismatch is 403 before any room lookup.
    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(gameService, never()).getusedLettersArray(anyString());
  }

  @Test
  void shouldRejectPlayerEndpointWhenPrincipalIsAnotherUser() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);
    authenticateAs(OTHER_USERNAME);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> multiplayerHangmanApi.getGameByRoom(ROOM_ID, USERNAME));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
  }

  @Test
  void shouldRejectPlayerEndpointWhenUnauthenticated() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);
    SecurityContextHolder.clearContext();

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> multiplayerHangmanApi.getGameByRoom(ROOM_ID, USERNAME));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  private GameRoomInfoDto buildRoomInfoWithPlayers() {

    HangmanGame game = new HangmanGame();
    game.setId(GAME_ID);

    RoomUserDto firstPlayer = new RoomUserDto();
    firstPlayer.setUserId(USER_ID);
    firstPlayer.setGameInfo(game);

    RoomUserDto secondPlayer = new RoomUserDto();
    secondPlayer.setUserId(OTHER_USER_ID);
    secondPlayer.setGameInfo(new HangmanGame());

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    infoDto.setFirstUser(firstPlayer);
    infoDto.setSecondUser(secondPlayer);
    return infoDto;
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void authenticateAs(String username) {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
  }

  private void stubUserByName(String username, String userId) {

    User user = new User(username, EMAIL, PASSWORD);
    user.setUserId(userId);
    when(userServiceClient.findByUsername(username)).thenReturn(user);
  }
}
