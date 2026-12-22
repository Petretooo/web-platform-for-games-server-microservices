package com.platform.hangman.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.AddPlayerCommand;
import com.platform.hangman.dto.GameRoomDto;
import com.platform.hangman.dto.GameRoomHangmanDto;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomResultsDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.GameRoomTryInfoDto;
import com.platform.hangman.dto.HangmanGameResponse;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.SubmitMoveCommand;
import com.platform.hangman.dto.User;
import com.platform.hangman.kafka.GameRecordProducerService;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gameroom.HangmanGameRoomService;
import com.platform.hangman.service.multiplayer.HangmanMultiplayerService;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.UserServiceException;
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

class HangmanRoomControllerTest {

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

  private HangmanRoomController controller;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    authenticateAs(USERNAME);
    controller =
        new HangmanRoomController(
            gameRoomService,
            gameService,
            hangmanMultiplayerService,
            userServiceClient,
            gameRecordProducerService);
  }

  @Test
  void shouldListRooms() {

    HangmanGameRoom firstRoom = new HangmanGameRoom();
    HangmanGameRoom secondRoom = new HangmanGameRoom();
    when(gameRoomService.getAllRooms()).thenReturn(List.of(firstRoom, secondRoom));

    GameRoomInfoDto firstInfo = new GameRoomInfoDto();
    GameRoomInfoDto secondInfo = new GameRoomInfoDto();
    when(gameRoomService.mapGameRoomToDto(firstRoom)).thenReturn(firstInfo);
    when(gameRoomService.mapGameRoomToDto(secondRoom)).thenReturn(secondInfo);

    ResponseEntity<List<GameRoomInfoDto>> response = controller.listRooms(1, 20);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(EXPECTED_ROOMS, response.getBody().size());
    assertEquals(List.of(firstInfo, secondInfo), response.getBody());
  }

  @Test
  void shouldGetRoom() {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = controller.getRoom(ROOM_ID);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
  }

  @Test
  void shouldCreateRoomAndPublishRecord() {

    GameRoomHangmanDto dto = new GameRoomHangmanDto(ROOM_NAME, USER_ID);
    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(ROOM_ID);
    when(gameRoomService.createHangmanGameRoom(ROOM_NAME)).thenReturn(room);

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.mapGameRoomToDto(room)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = controller.createRoom(dto);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
    assertEquals(
        HangmanRoomController.ROOMS_BASE_PATH + "/" + ROOM_ID,
        response.getHeaders().getLocation().toString());
    verify(gameRecordProducerService)
        .sendGameRecord(HangmanRoomController.CREATE_GAME_ROOM_ENDPOINT, GameMode.MULTIPLAYER);
  }

  @Test
  void shouldRejectNullBodyWithoutPublishingRecord() {

    ResponseEntity<GameRoomInfoDto> response = controller.createRoom(null);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    verify(gameRoomService, never()).createHangmanGameRoom(anyString());
    verify(gameRoomService, never()).mapGameRoomToDto(any());
    verifyNoInteractions(gameRecordProducerService);
  }

  @Test
  void shouldDeleteRoom() {

    ResponseEntity<Void> response = controller.deleteRoom(ROOM_ID);

    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    verify(gameRoomService).deleteGameRoom(ROOM_ID);
    verifyNoInteractions(gameService, hangmanMultiplayerService);
  }

  @Test
  void shouldGetPlayerGame() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    ResponseEntity<HangmanGameResponse> response = controller.getPlayerGame(ROOM_ID, USERNAME);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(GAME_ID, response.getBody().id());
  }

  @Test
  void shouldListPlayerMoves() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    List<String> letters = List.of(LETTER);
    when(gameService.getusedLettersArray(GAME_ID)).thenReturn(letters);

    ResponseEntity<List<String>> response = controller.listPlayerMoves(ROOM_ID, USERNAME);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(letters, response.getBody());
  }

  @Test
  void shouldSubmitPlayerMove() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    ResponseEntity<Void> response =
        controller.submitPlayerMove(ROOM_ID, USERNAME, new SubmitMoveCommand(LETTER));

    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    verify(gameService).enterCharacter(GAME_ID, LETTER);
  }

  @Test
  void shouldGetPlayerAlphabet() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    stubUserByName(USERNAME, USER_ID);

    List<Character> characters = List.of('a', 'b');
    when(gameService.getUnusedCharacters(GAME_ID)).thenReturn(characters);

    ResponseEntity<List<Character>> response = controller.getPlayerAlphabet(ROOM_ID, USERNAME);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(characters, response.getBody());
  }

  @Test
  void shouldAddPlayer() {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response =
        controller.addPlayer(ROOM_ID, new AddPlayerCommand(USER_ID));

    verify(gameRoomService)
        .joinGameRoom(
            argThat(dto -> ROOM_ID.equals(dto.getGameRoomId()) && USER_ID.equals(dto.getUserId())));
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
  }

  @Test
  void shouldRemovePlayer() {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);

    ResponseEntity<GameRoomInfoDto> response = controller.removePlayer(ROOM_ID, USER_ID);

    verify(gameRoomService)
        .leaveGameRoom(
            argThat(dto -> ROOM_ID.equals(dto.getGameRoomId()) && USER_ID.equals(dto.getUserId())));
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(infoDto, response.getBody());
  }

  @Test
  void shouldValidateMove() {

    GameRoomInfoDto infoDto = new GameRoomInfoDto();
    GameRoomTryDto tryDto = new GameRoomTryDto();

    GameRoomDto gameRoomDto = new GameRoomDto();
    gameRoomDto.setGameRoomInfoDto(infoDto);
    gameRoomDto.setGameRoomTryDto(tryDto);

    GameRoomResultsDto resultsDto = new GameRoomResultsDto(true);
    when(hangmanMultiplayerService.checkGameRoom(infoDto, tryDto)).thenReturn(resultsDto);

    ResponseEntity<GameRoomResultsDto> response = controller.validateMove(ROOM_ID, gameRoomDto);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(resultsDto, response.getBody());
  }

  @Test
  void shouldRecordMove() {

    GameRoomTryDto tryDto = new GameRoomTryDto();

    GameRoomTryInfoDto tryInfoDto = new GameRoomTryInfoDto();
    tryInfoDto.setGameRoomId(ROOM_ID);
    tryInfoDto.setGameRoomTryDto(tryDto);

    GameRoomInfoDto updatedInfo = new GameRoomInfoDto();
    when(hangmanMultiplayerService.makeTry(ROOM_ID, tryDto)).thenReturn(updatedInfo);

    ResponseEntity<GameRoomInfoDto> response = controller.recordMove(ROOM_ID, tryInfoDto);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(updatedInfo, response.getBody());
  }

  @Test
  void shouldRaiseUserServiceExceptionWhenTheUserLookupFails() {

    GameRoomInfoDto infoDto = buildRoomInfoWithPlayers();
    when(gameRoomService.getGameRoomInfo(ROOM_ID)).thenReturn(infoDto);
    when(userServiceClient.findByUsername(USERNAME))
        .thenThrow(new RestClientException(USER_SERVICE_ERROR));

    assertThrows(UserServiceException.class, () -> controller.getPlayerGame(ROOM_ID, USERNAME));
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
            () -> controller.getPlayerGame(ROOM_ID, "intruder"));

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
            () -> controller.getPlayerGame(ROOM_ID, USERNAME));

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
            () -> controller.getPlayerGame(ROOM_ID, USERNAME));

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
