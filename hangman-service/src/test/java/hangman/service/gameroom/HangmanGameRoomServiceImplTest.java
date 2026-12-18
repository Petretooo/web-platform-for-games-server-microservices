package hangman.service.gameroom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomPlayerDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameRoom;
import hangman.model.Word;
import hangman.repository.gameroom.HangmanGameRoomRepository;
import hangman.service.alphabet.AlphabetService;
import hangman.service.game.HangmanGameService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.userstats.UserStatsService;
import hangman.service.word.WordService;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.client.RestTemplate;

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

  @Mock private RestTemplate restTemplate;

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

    when(gameRoomRepository.findByActiveTrue()).thenReturn(expectedRooms);

    List<HangmanGameRoom> result = gameRoomService.getAllRooms();

    assertEquals(expectedRooms, result);
    verify(gameRoomRepository).findByActiveTrue();
  }

  @Test
  void shouldGetGameRoom() {

    HangmanGameRoom expectedRoom = new HangmanGameRoom();

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(expectedRoom);

    HangmanGameRoom result = gameRoomService.getGameRoom(GAME_ROOM_ID);

    assertEquals(expectedRoom, result);
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
  }

  @Test
  void shouldCreateHangmanGameRoom() {

    HangmanGameRoom expectedRoom = new HangmanGameRoom();

    when(wordService.randomWordGenerator()).thenReturn(new Word());
    when(gameRoomRepository.save(any(HangmanGameRoom.class))).thenReturn(expectedRoom);

    HangmanGameRoom result = gameRoomService.createHangmanGameRoom(ROOM_NAME);

    assertEquals(ROOM_NAME, result.getGameRoomName());
    assertTrue(result.isActive());
    verify(wordService).randomWordGenerator();
    verify(gameRoomRepository).save(any(HangmanGameRoom.class));
  }

  @Test
  void shouldDeleteGameRoom() {

    gameRoomService.deleteGameRoom(GAME_ROOM_ID);

    verify(gameRoomRepository).deleteById(GAME_ROOM_ID);
  }

  @Test
  void shouldAddSecondPlayer() {

    HangmanGameRoom room = new HangmanGameRoom();

    User user = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findById(GAME_ROOM_ID)).thenReturn(Optional.of(room));
    when(restTemplate.getForObject(anyString(), any(), anyString())).thenReturn(user);

    boolean result = gameRoomService.addSecondPlayer(GAME_ROOM_ID, SECOND_PLAYER_ID);

    assertTrue(result);
    assertEquals(SECOND_PLAYER_ID, room.getSecondUserId());
    verify(gameRoomRepository).findById(GAME_ROOM_ID);
    verify(restTemplate).getForObject(anyString(), any(), anyString());
  }

  @Test
  void shouldAddSecondPlayerWhenUserMissing() {

    HangmanGameRoom room = new HangmanGameRoom();

    when(gameRoomRepository.findById(GAME_ROOM_ID)).thenReturn(Optional.of(room));
    when(restTemplate.getForObject(anyString(), any(), anyString())).thenReturn(null);

    boolean result = gameRoomService.addSecondPlayer(GAME_ROOM_ID, SECOND_PLAYER_ID);

    assertFalse(result);
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findById(GAME_ROOM_ID);
    verify(restTemplate).getForObject(anyString(), any(), anyString());
  }

  @Test
  void shouldThrowWhenAddSecondPlayerRoomMissing() {

    when(gameRoomRepository.findById(GAME_ROOM_ID)).thenReturn(Optional.empty());

    assertThrows(
        NoSuchElementException.class,
        () -> gameRoomService.addSecondPlayer(GAME_ROOM_ID, SECOND_PLAYER_ID));

    verify(gameRoomRepository).findById(GAME_ROOM_ID);
  }

  @Test
  void shouldThrowWhenGetGameRoomInfoRoomMissing() {

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(null);

    assertThrows(NullPointerException.class, () -> gameRoomService.getGameRoomInfo(GAME_ROOM_ID));

    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
  }

  @Test
  void shouldMapGameRoomToDto() {

    HangmanGameRoom room = roomWithBothPlayers();
    room.setFirstUserGame(game(GAME_ID));
    room.setSecondUserGame(game(SECOND_GAME_ID));

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);
    when(restTemplate.getForObject(anyString(), any(), eq(SECOND_USER_ID))).thenReturn(secondUser);

    GameRoomInfoDto result = gameRoomService.mapGameRoomToDto(room);

    assertEquals(GAME_ROOM_ID, result.getGameRoomId());
    assertEquals(ROOM_NAME, result.getGameRoomName());
    assertEquals(GAME_TITLE, result.getGameTitle());
    assertEquals(WORD, result.getWord());
    assertNotNull(result.getFirstUser());
    assertNotNull(result.getSecondUser());
    assertEquals(GAME_ID, result.getFirstUser().getGameInfo().getId());
    assertEquals(SECOND_GAME_ID, result.getSecondUser().getGameInfo().getId());
    verify(restTemplate).getForObject(anyString(), any(), eq(FIRST_USER_ID));
    verify(restTemplate).getForObject(anyString(), any(), eq(SECOND_USER_ID));
  }

  @Test
  void shouldCreateMissingGameWhenMappingRoom() {

    HangmanGameRoom room = roomWithBothPlayers();

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    HangmanGame createdGame = game(GAME_ID);
    createdGame.setCurrentWord(WORD);

    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);
    when(restTemplate.getForObject(anyString(), any(), eq(SECOND_USER_ID))).thenReturn(secondUser);
    when(gameService.createGameWithWord(any(User.class), eq(WORD))).thenReturn(createdGame);

    GameRoomInfoDto result = gameRoomService.mapGameRoomToDto(room);

    assertNotNull(result.getFirstUser());
    assertNotNull(result.getSecondUser());
    assertEquals(GAME_ID, result.getFirstUser().getGameInfo().getId());
    // Both players had no game yet, so one game per player was created and recorded.
    verify(gameService, times(2)).createGameWithWord(any(User.class), eq(WORD));
    verify(userStatsService).save(firstUser, WORD);
    verify(userStatsService).save(secondUser, WORD);
    verify(gameStatsService, times(2)).saveGameStats(createdGame);
    verify(alphabetService, times(2)).getUnusedCharacters(GAME_ID);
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

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);
    when(restTemplate.getForObject(anyString(), any(), eq(SECOND_USER_ID))).thenReturn(secondUser);

    GameRoomInfoDto result = gameRoomService.makeTry(GAME_ROOM_ID, message);

    assertNotNull(result);
    assertEquals(FIRST_USER_ID, result.getFirstUser().getUserId());
    verify(gameService).enterCharacter(GAME_ID, LETTER_A);
    verify(alphabetService).getUnusedCharacters(GAME_ID);
  }

  @Test
  void shouldChangeGameForUser() {

    RoomUserDto roomUserDto = new RoomUserDto();
    roomUserDto.setGameInfo(game(GAME_ID));

    gameRoomService.changeGameForUser(roomUserDto, LETTER_A);

    verify(gameService).enterCharacter(GAME_ID, LETTER_A);
    verify(alphabetService).getUnusedCharacters(GAME_ID);
  }

  @Test
  void shouldJoinGameRoomWithEmptySlot() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);

    GameRoomPlayerDto roomPlayerDto = new GameRoomPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);

    gameRoomService.joinGameRoom(roomPlayerDto);

    assertEquals(FIRST_USER_ID, room.getFirstUserId());
    assertEquals(firstUser, room.getFirstUser());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
    verify(restTemplate, times(1)).getForObject(anyString(), any(), eq(FIRST_USER_ID));
  }

  @Test
  void shouldNotJoinGameRoomWhenUserAlreadyInRoom() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(FIRST_USER_ID);

    GameRoomPlayerDto roomPlayerDto = new GameRoomPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);

    gameRoomService.joinGameRoom(roomPlayerDto);

    assertNull(room.getFirstUser());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
  }

  @Test
  void shouldLeaveGameRoomAsFirstUser() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(FIRST_USER_ID);

    GameRoomPlayerDto roomPlayerDto = new GameRoomPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);

    gameRoomService.leaveGameRoom(roomPlayerDto);

    assertNull(room.getFirstUserId());
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
    verify(restTemplate).getForObject(anyString(), any(), eq(FIRST_USER_ID));
  }

  @Test
  void shouldLeaveGameRoomAsSecondUser() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(FIRST_USER_ID);
    room.setSecondUserId(SECOND_USER_ID);

    GameRoomPlayerDto roomPlayerDto = new GameRoomPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(SECOND_USER_ID);

    User firstUser = user(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD, FIRST_USER_ID);
    User secondUser = user(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD, SECOND_USER_ID);

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), any(), eq(FIRST_USER_ID))).thenReturn(firstUser);
    when(restTemplate.getForObject(anyString(), any(), eq(SECOND_USER_ID))).thenReturn(secondUser);

    gameRoomService.leaveGameRoom(roomPlayerDto);

    assertEquals(FIRST_USER_ID, room.getFirstUserId());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
  }

  @Test
  void shouldNotChangeRoomWhenStrangerLeaves() {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomId(GAME_ROOM_ID);
    room.setFirstUserId(OTHER_USER_ID);

    GameRoomPlayerDto roomPlayerDto = new GameRoomPlayerDto();
    roomPlayerDto.setGameRoomId(GAME_ROOM_ID);
    roomPlayerDto.setUserId(STRANGER_ID);

    User otherUser = user(OTHER_USER, OTHER_USER_EMAIL, OTHER_USER_PASSWORD, OTHER_USER_ID);

    when(gameRoomRepository.findByGameRoomId(GAME_ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), any(), eq(OTHER_USER_ID))).thenReturn(otherUser);

    gameRoomService.leaveGameRoom(roomPlayerDto);

    assertEquals(OTHER_USER_ID, room.getFirstUserId());
    assertNull(room.getSecondUserId());
    verify(gameRoomRepository).findByGameRoomId(GAME_ROOM_ID);
    verify(restTemplate).getForObject(anyString(), any(), eq(OTHER_USER_ID));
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
}
