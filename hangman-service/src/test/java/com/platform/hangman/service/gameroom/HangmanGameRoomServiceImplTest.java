package com.platform.hangman.service.gameroom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.HangmanPlayerDto;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.model.Word;
import com.platform.hangman.repository.gameroom.HangmanGameRoomRepository;
import com.platform.hangman.service.alphabet.AlphabetService;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gamestats.GameStatsService;
import com.platform.hangman.service.userstats.UserStatsService;
import com.platform.hangman.service.word.WordService;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class HangmanGameRoomServiceImplTest {

  private static final String GAME_ROOM_ID = "gameRoomId";
  private static final String ROOM_NAME = "roomName";
  private static final String GAME_TITLE = "HANGMAN";
  private static final String WORD = "word";
  private static final String GAME_ID = "gameId";
  private static final String SECOND_GAME_ID = "secondGameId";
  private static final String LETTER_A = "A";

  private static final String FIRST_USER_ID = "firstUserId";
  private static final String FIRST_USER = "firstUser";
  private static final String FIRST_USER_EMAIL = "firstUserEmail";
  private static final String FIRST_USER_PASSWORD = "firstUserPassword";

  private static final String SECOND_USER_ID = "secondUserId";
  private static final String SECOND_USER = "secondUser";
  private static final String SECOND_USER_EMAIL = "secondUserEmail";
  private static final String SECOND_USER_PASSWORD = "secondUserPassword";

  private static final String OTHER_USER_ID = "otherUserId";
  private static final String OTHER_USER = "otherUser";
  private static final String OTHER_USER_EMAIL = "otherUserEmail";
  private static final String OTHER_USER_PASSWORD = "otherUserPassword";

  private static final String STRANGER_ID = "strangerId";
  private static final String SECOND_PLAYER_ID = "secondPlayerId";

  @Mock private HangmanGameRoomRepository gameRoomRepository;

  @Mock private UserStatsService userStatsService;

  @Mock private HangmanGameService gameService;

  @Mock private AlphabetService alphabetService;

  @Mock private WordService wordService;

  @Mock private UserServiceClient userServiceClient;

  @Mock private GameStatsService gameStatsService;

  @InjectMocks private HangmanGameRoomServiceImpl gameRoomService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldGetAllRooms() {

    HangmanGameRoom room1 = new HangmanGameRoom();
    HangmanGameRoom room2 = new HangmanGameRoom();
    List<HangmanGameRoom> expectedRooms = Arrays.asList(room1, room2);

    when(gameRoomRepository.findActiveWithGames()).thenReturn(expectedRooms);

    List<HangmanGameRoom> result = gameRoomService.getAllRooms();

    assertEquals(expectedRooms, result);
    verify(gameRoomRepository).findActiveWithGames();
  }

  @Test
  void shouldGetGameRoom() {

    HangmanGameRoom expectedRoom = new HangmanGameRoom();

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(expectedRoom);

    HangmanGameRoom result = gameRoomService.getRoom(GAME_ROOM_ID);

    assertEquals(expectedRoom, result);
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
  }

  @Test
  void shouldCreateHangmanGameRoom() {

    HangmanGameRoom expectedRoom = new HangmanGameRoom();

    when(wordService.generateRandomWord()).thenReturn(new Word());
    when(gameRoomRepository.save(any(HangmanGameRoom.class))).thenReturn(expectedRoom);

    HangmanGameRoom result = gameRoomService.createRoom(ROOM_NAME);

    assertEquals(ROOM_NAME, result.getGameRoomName());
    assertTrue(result.isActive());
    verify(wordService).generateRandomWord();
    verify(gameRoomRepository).save(any(HangmanGameRoom.class));
  }

  @Test
  void shouldDeleteGameRoom() {

    HangmanGame firstGame = new HangmanGame();
    firstGame.setId(GAME_ID);
    HangmanGame secondGame = new HangmanGame();
    secondGame.setId(SECOND_GAME_ID);
    HangmanGameRoom room = new HangmanGameRoom();
    room.setFirstUserGame(firstGame);
    room.setSecondUserGame(secondGame);
    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);

    gameRoomService.deleteRoom(GAME_ROOM_ID);

    // No JPA REMOVE cascade (CODE-04): both games are deleted explicitly, then the room.
    verify(gameService).deleteGame(GAME_ID);
    verify(gameService).deleteGame(SECOND_GAME_ID);
    verify(gameRoomRepository).deleteById(GAME_ROOM_ID);
  }

  @Test
  void shouldDeleteUnknownGameRoomWithoutDeletingGames() {

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(null);

    gameRoomService.deleteRoom(GAME_ROOM_ID);

    verify(gameService, org.mockito.Mockito.never())
        .deleteGame(org.mockito.ArgumentMatchers.anyString());
    verify(gameRoomRepository).deleteById(GAME_ROOM_ID);
  }

  @Test
  void shouldThrowWhenGetGameRoomInfoRoomMissing() {

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(null);

    assertThrows(
        jakarta.persistence.EntityNotFoundException.class,
        () -> gameRoomService.getRoomInfo(GAME_ROOM_ID));

    verify(gameRoomRepository).findByGameRoomIdForUpdate(GAME_ROOM_ID);
  }

  @Test
  void shouldMapGameRoomToDto() {

    HangmanGameRoom room = roomWithBothPlayers();
    room.setFirstUserGame(game(GAME_ID));
    room.setSecondUserGame(game(SECOND_GAME_ID));

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    GameRoomInfoDto result = gameRoomService.toGameRoomInfoDto(room);

    assertEquals(GAME_ROOM_ID, result.getGameRoomId());
    assertEquals(ROOM_NAME, result.getGameRoomName());
    assertEquals(GAME_TITLE, result.getGameTitle());
    assertEquals(WORD, result.getWord());
    assertNotNull(result.getFirstUser());
    assertNotNull(result.getSecondUser());
    assertEquals(GAME_ID, result.getFirstUser().getGameInfo().getId());
    assertEquals(SECOND_GAME_ID, result.getSecondUser().getGameInfo().getId());
    verify(userServiceClient).findById(FIRST_USER_ID);
    verify(userServiceClient).findById(SECOND_USER_ID);
  }

  @Test
  void shouldCreateMissingGameWhenMappingRoom() {

    HangmanGameRoom room = roomWithBothPlayers();

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    HangmanGame createdGame = game(GAME_ID);
    createdGame.setCurrentWord(WORD);

    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);
    when(gameService.createGameWithWord(any(User.class), eq(WORD))).thenReturn(createdGame);

    GameRoomInfoDto result = gameRoomService.toGameRoomInfoDto(room);

    assertNotNull(result.getFirstUser());
    assertNotNull(result.getSecondUser());
    assertEquals(GAME_ID, result.getFirstUser().getGameInfo().getId());
    // Both players had no game yet, so one game per player was created and recorded.
    verify(gameService, times(2)).createGameWithWord(any(User.class), eq(WORD));
    verify(userStatsService).saveForUser(firstUser, WORD);
    verify(userStatsService).saveForUser(secondUser, WORD);
    verify(gameStatsService, times(2)).saveGameStats(createdGame);
    verify(alphabetService, times(2)).getUnusedLetters(GAME_ID);
  }

  @Test
  void shouldMakeTry() {

    HangmanGameRoom room = roomWithBothPlayers();
    room.setFirstUserGame(game(GAME_ID));
    room.setSecondUserGame(game(SECOND_GAME_ID));

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId(FIRST_USER_ID);
    message.setMessage(LETTER_A);

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    GameRoomInfoDto result = gameRoomService.recordTry(GAME_ROOM_ID, message);

    assertNotNull(result);
    assertEquals(FIRST_USER_ID, result.getFirstUser().getUserId());
    verify(gameService).submitLetter(GAME_ID, LETTER_A);
    verify(alphabetService).getUnusedLetters(GAME_ID);
  }

  @Test
  void shouldChangeGameForUser() {

    RoomUserDto roomUserDto = new RoomUserDto();
    roomUserDto.setGameInfo(game(GAME_ID));

    gameRoomService.changeGameForUser(roomUserDto, LETTER_A);

    verify(gameService).submitLetter(GAME_ID, LETTER_A);
    verify(alphabetService).getUnusedLetters(GAME_ID);
  }

  @Test
  void shouldJoinGameRoomWithEmptySlot() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    gameRoomService.joinRoom(roomPlayerDto);

    assertEquals(FIRST_USER_ID, room.getFirstUserId());
    assertEquals(firstUser, room.getFirstUser());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomIdForUpdate(GAME_ROOM_ID);
    verify(userServiceClient, times(1)).findById(FIRST_USER_ID);
  }

  @Test
  void shouldNotJoinGameRoomWhenUserAlreadyInRoom() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(FIRST_USER_ID);

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    gameRoomService.joinRoom(roomPlayerDto);

    assertNull(room.getFirstUser());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomIdForUpdate(GAME_ROOM_ID);
  }

  @Test
  void shouldLeaveGameRoomAsFirstUser() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(FIRST_USER_ID);

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    gameRoomService.leaveRoom(roomPlayerDto);

    assertNull(room.getFirstUserId());
    verify(gameRoomRepository).findByGameRoomIdForUpdate(GAME_ROOM_ID);
    verify(userServiceClient).findById(FIRST_USER_ID);
  }

  @Test
  void shouldLeaveGameRoomAsSecondUser() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(FIRST_USER_ID);
    room.setSecondUserId(SECOND_USER_ID);

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(SECOND_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    gameRoomService.leaveRoom(roomPlayerDto);

    assertEquals(FIRST_USER_ID, room.getFirstUserId());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomIdForUpdate(GAME_ROOM_ID);
  }

  @Test
  void shouldNotChangeRoomWhenStrangerLeaves() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(OTHER_USER_ID);

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(STRANGER_ID);

    User otherUser = user(OTHER_USER, OTHER_USER_EMAIL, OTHER_USER_PASSWORD, OTHER_USER_ID);

    when(gameRoomRepository.findByGameRoomIdForUpdate(GAME_ROOM_ID)).thenReturn(room);
    when(userServiceClient.findById(OTHER_USER_ID)).thenReturn(otherUser);

    gameRoomService.leaveRoom(roomPlayerDto);

    assertEquals(OTHER_USER_ID, room.getFirstUserId());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomIdForUpdate(GAME_ROOM_ID);
    verify(userServiceClient).findById(OTHER_USER_ID);
  }

  private HangmanGameRoom roomWithBothPlayers() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setGameRoomName(ROOM_NAME);
    room.setGameTitle(GAME_TITLE);
    room.setWord(WORD);
    room.setFirstUserId(FIRST_USER_ID);
    room.setSecondUserId(SECOND_USER_ID);

    return room;
  }

  private HangmanGame game(String gameId) {

    HangmanGame game = new HangmanGame();
    game.setId(gameId);

    return game;
  }

  private User user(String username, String email, String password, String userId) {

    User user = new User(username, email, password);
    user.setUserId(userId);

    return user;
  }

  @Test
  void testMarkReadyTransitionsWaitingRoomToReadyWhenBothPlayersAreReady() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId("room-1");
    room.setFirstUserId("user-1");
    room.setSecondUserId("user-2");
    room.setRoomState(com.platform.common.room.RoomState.WAITING);
    room.setFirstUserReady(true);
    when(gameRoomRepository.findByGameRoomIdForUpdate("room-1")).thenReturn(room);

    gameRoomService.markReady("room-1", "user-2");

    org.junit.jupiter.api.Assertions.assertTrue(room.isSecondUserReady());
    org.junit.jupiter.api.Assertions.assertEquals(
        com.platform.common.room.RoomState.READY, room.getRoomState());
    org.junit.jupiter.api.Assertions.assertTrue(room.isActive());
  }

  @Test
  void testMarkReadyRejectsTerminalRooms() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId("room-1");
    room.setFirstUserId("user-1");
    room.setRoomState(com.platform.common.room.RoomState.FINISHED);
    when(gameRoomRepository.findByGameRoomIdForUpdate("room-1")).thenReturn(room);

    org.junit.jupiter.api.Assertions.assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> gameRoomService.markReady("room-1", "user-1"));
  }
}
