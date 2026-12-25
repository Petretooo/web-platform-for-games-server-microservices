package com.platform.tictactoe.service.gameroom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.client.UserServiceClient;
import com.platform.tictactoe.dto.TicTacToePlayerDto;
import com.platform.tictactoe.dto.User;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.model.TicTacToeGameUser;
import com.platform.tictactoe.model.TicTacToeGameUserId;
import com.platform.tictactoe.repository.gameroom.TicTacToeGameRoomRepository;
import com.platform.tictactoe.repository.gameuser.TicTacToeGameUserRepository;
import com.platform.tictactoe.service.game.TicTacToeGameService;
import com.platform.tictactoe.util.GameTitle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class TicTacToeGameRoomServiceImplTest {

  private static final String SECOND_USER_PASSWORD = "12345679";
  private static final String SECOND_USER_EMAIL = "second.user@gmail.com";
  private static final String FIRST_USER_PASSWORD = "123456789";
  private static final String FIRST_USER_EMAIL = "first.user@gmail.com";
  private static final String SECOND_USER_ID = "second-user-id";
  private static final String FIRST_USER_ID = "first-user-id";
  private static final String SECOND_USER_SYMBOL_O = "O";
  private static final String SECOND_USER = "John";
  private static final String ROOM_NAME = "room-name";
  private static final String TIC_TAC_TOE_GAME_ROOM_ONE_ID = "tic-tac-toe-game-room-one";
  private static final String FIRST_USER_SYMBOL_X = "X";
  private static final String FIRST_USER = "Peter";
  private static final String TIC_TAC_TOE_GAME__FIRST_ID = "tic-tac-toe-first-game-id";
  private static final String TIC_TAC_TOE_GAME_SECOND_ID = "tic-tac-toe-second-game-id";

  @Mock private TicTacToeGameRoomRepository gameRoomRepository;

  @Mock private TicTacToeGameService gameService;

  @Mock private UserServiceClient userServiceClient;

  // P1 fix: leaveRoom now deletes the join row explicitly via this repository.
  @Mock private TicTacToeGameUserRepository ticTacToeGameUserRepository;

  @InjectMocks private TicTacToeGameRoomServiceImpl gameRoomService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void authenticateAs(String username) {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
  }

  @Test
  void shouldGetAllRooms() {

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);
    TicTacToeGame secondGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME_SECOND_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUser(FIRST_USER);
    gameRoomOne.setFirstUserSymbol(FIRST_USER_SYMBOL_X);
    gameRoomOne.setGame(firstGame);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoomOne.setGameRoomName(ROOM_NAME);
    gameRoomOne.setGameTitle(GameTitle.TICTACTOE.name());
    gameRoomOne.setSecondUser(SECOND_USER);
    gameRoomOne.setSecondUserSymbol(SECOND_USER_SYMBOL_O);

    TicTacToeGameRoom gameRoomTwo = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUser(FIRST_USER);
    gameRoomOne.setFirstUserSymbol(FIRST_USER_SYMBOL_X);
    gameRoomOne.setGame(secondGame);
    gameRoomOne.setGameRoomId("tic-tac-toe-game-room-two");
    gameRoomOne.setGameRoomName(ROOM_NAME);
    gameRoomOne.setGameTitle("TICTACTOE");
    gameRoomOne.setSecondUser(SECOND_USER);
    gameRoomOne.setSecondUserSymbol(SECOND_USER_SYMBOL_O);

    List<TicTacToeGameRoom> gameRooms = new ArrayList<>();
    gameRooms.add(gameRoomOne);
    gameRooms.add(gameRoomTwo);

    when(gameRoomRepository.findActiveWithGameAndUsers()).thenReturn(gameRooms);

    List<TicTacToeGameRoom> result = gameRoomService.getAllRooms();

    verify(gameRoomRepository).findActiveWithGameAndUsers();
    assertEquals(gameRooms, result);
  }

  @Test
  void shouldGetGameRoom() {

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();

    when(gameRoomRepository.findByGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeGameRoom result = gameRoomService.getRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    verify(gameRoomRepository).findByGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    assertEquals(gameRoom, result);
  }

  @Test
  void shouldCreateTicTacToeGameRoom() {

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUser(null);
    gameRoomOne.setFirstUserSymbol(FIRST_USER_SYMBOL_X);
    gameRoomOne.setGame(firstGame);
    gameRoomOne.setGameRoomId(null);
    gameRoomOne.setGameRoomName(ROOM_NAME);
    gameRoomOne.setGameTitle(GameTitle.TICTACTOE.name());
    gameRoomOne.setSecondUser(null);
    gameRoomOne.setSecondUserSymbol(SECOND_USER_SYMBOL_O);

    when(gameService.createGame()).thenReturn(firstGame);
    when(gameRoomRepository.save(gameRoomOne)).thenReturn(gameRoomOne);

    TicTacToeGameRoom result = gameRoomService.createRoom(ROOM_NAME);

    verify(gameService).createGame();

    assertNull(result.getFirstUser());
    assertNull(result.getSecondUser());
    assertNotNull(result.getGame());
  }

  @Test
  void shouldDeleteGameRoom() {

    TicTacToeGame game = new TicTacToeGame();
    game.setId(TIC_TAC_TOE_GAME__FIRST_ID);
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGame(game);
    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(room);

    gameRoomService.deleteRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    // No JPA REMOVE cascade (CODE-04): the game is deleted explicitly, then the room.
    verify(gameService).deleteGame(TIC_TAC_TOE_GAME__FIRST_ID);
    verify(gameRoomRepository).deleteById(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
  }

  @Test
  void shouldDeleteUnknownGameRoomWithoutDeletingAGame() {

    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(null);

    gameRoomService.deleteRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    verify(gameService, org.mockito.Mockito.never())
        .deleteGame(org.mockito.ArgumentMatchers.anyString());
    verify(gameRoomRepository).deleteById(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
  }

  @Test
  void shouldJoinGameRoom() {

    TicTacToePlayerDto firstUserDto = new TicTacToePlayerDto();
    firstUserDto.setUserId(FIRST_USER_ID);
    firstUserDto.setGameRoomId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToePlayerDto secondUserDto = new TicTacToePlayerDto();
    secondUserDto.setUserId(SECOND_USER_ID);
    secondUserDto.setGameRoomId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUserSymbol(FIRST_USER_SYMBOL_X);
    gameRoomOne.setGame(firstGame);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoomOne.setGameRoomName(ROOM_NAME);
    gameRoomOne.setGameTitle(GameTitle.TICTACTOE.name());
    gameRoomOne.setSecondUserSymbol(SECOND_USER_SYMBOL_O);

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    User secondUser =
        new User(SECOND_USER_ID, SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD);

    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME__FIRST_ID))
        .thenReturn(gameRoomOne);
    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    authenticateAs(FIRST_USER);
    gameRoomService.joinRoom(firstUserDto);
    authenticateAs(SECOND_USER);
    gameRoomService.joinRoom(secondUserDto);

    verify(userServiceClient).findById(FIRST_USER_ID);

    assertEquals(2, gameRoomOne.getGame().getUsers().size());
    assertEquals(FIRST_USER_ID, gameRoomOne.getFirstUser());
    assertEquals(SECOND_USER_ID, gameRoomOne.getSecondUser());
  }

  @Test
  void shouldRejectThirdUserWithoutAddingJoinRow() {

    TicTacToePlayerDto thirdUserDto = new TicTacToePlayerDto();
    thirdUserDto.setUserId("third-user-id");
    thirdUserDto.setGameRoomId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);
    firstGame.setUsers(new HashSet<>());

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUser(FIRST_USER_ID);
    gameRoomOne.setSecondUser(SECOND_USER_ID);
    gameRoomOne.setGame(firstGame);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    User thirdUser = new User("third-user-id", "Third", "third@example.com", "password");

    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME__FIRST_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById("third-user-id")).thenReturn(thirdUser);

    authenticateAs("Third");
    gameRoomService.joinRoom(thirdUserDto);

    assertEquals(0, gameRoomOne.getGame().getUsers().size());
    assertEquals(FIRST_USER_ID, gameRoomOne.getFirstUser());
    assertEquals(SECOND_USER_ID, gameRoomOne.getSecondUser());
  }

  @SuppressWarnings("deprecation")
  @Test
  void shouldLeaveGameRoom() {

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);

    TicTacToePlayerDto firstUserDto = new TicTacToePlayerDto();
    firstUserDto.setUserId(FIRST_USER_ID);
    firstUserDto.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    TicTacToePlayerDto secondUserDto = new TicTacToePlayerDto();
    secondUserDto.setUserId(SECOND_USER_ID);
    secondUserDto.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    TicTacToeGameUser ticTacToeGameUser = new TicTacToeGameUser();
    TicTacToeGameUserId gameUserId = new TicTacToeGameUserId();
    gameUserId.setUserId(FIRST_USER_ID);
    gameUserId.setGameId(TIC_TAC_TOE_GAME__FIRST_ID);
    ticTacToeGameUser.setTictactoeGameUserId(gameUserId);

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);

    Set<TicTacToeGameUser> setGameUsers = new HashSet<TicTacToeGameUser>();
    setGameUsers.add(ticTacToeGameUser);
    firstGame.setUsers(setGameUsers);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUser(FIRST_USER_ID);
    gameRoomOne.setFirstUserSymbol(FIRST_USER_SYMBOL_X);
    gameRoomOne.setGame(firstGame);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoomOne.setGameRoomName(ROOM_NAME);
    gameRoomOne.setGameTitle(GameTitle.TICTACTOE.name());
    gameRoomOne.setSecondUser(SECOND_USER_ID);
    gameRoomOne.setSecondUserSymbol(SECOND_USER_SYMBOL_O);

    when(gameRoomRepository.findByIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    // P1 fix: the join row must be deleted explicitly - the old
    // getUsers().remove(user) was a type-mismatch no-op that leaked rows.
    when(ticTacToeGameUserRepository.findById(any())).thenReturn(Optional.of(ticTacToeGameUser));

    authenticateAs(FIRST_USER);
    gameRoomService.leaveRoom(firstUserDto);

    verify(userServiceClient).findById(FIRST_USER_ID);
    verify(ticTacToeGameUserRepository).delete(ticTacToeGameUser);

    assertNull(gameRoomOne.getFirstUser());
  }

  @Test
  void shouldRejectJoinWhenPrincipalIsAnotherUser() {

    TicTacToePlayerDto firstUserDto = new TicTacToePlayerDto();
    firstUserDto.setUserId(FIRST_USER_ID);
    firstUserDto.setGameRoomId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME__FIRST_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    authenticateAs(SECOND_USER);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> gameRoomService.joinRoom(firstUserDto));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
  }

  @Test
  void shouldRejectJoinWhenUnauthenticated() {

    TicTacToePlayerDto firstUserDto = new TicTacToePlayerDto();
    firstUserDto.setUserId(FIRST_USER_ID);
    firstUserDto.setGameRoomId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    when(gameRoomRepository.findByGameRoomIdForUpdate(TIC_TAC_TOE_GAME__FIRST_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> gameRoomService.joinRoom(firstUserDto));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  @Test
  void shouldRejectLeaveWhenPrincipalIsAnotherUser() {

    TicTacToePlayerDto firstUserDto = new TicTacToePlayerDto();
    firstUserDto.setUserId(FIRST_USER_ID);
    firstUserDto.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setFirstUser(FIRST_USER_ID);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    when(gameRoomRepository.findByIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    authenticateAs(SECOND_USER);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> gameRoomService.leaveRoom(firstUserDto));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    // A rejected leave must not free the slot or delete the join row.
    assertEquals(FIRST_USER_ID, gameRoomOne.getFirstUser());
    verify(ticTacToeGameUserRepository, org.mockito.Mockito.never()).delete(any());
  }

  @Test
  void shouldRejectLeaveWhenUnauthenticated() {

    TicTacToePlayerDto firstUserDto = new TicTacToePlayerDto();
    firstUserDto.setUserId(FIRST_USER_ID);
    firstUserDto.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setFirstUser(FIRST_USER_ID);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    when(gameRoomRepository.findByIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(gameRoomOne);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> gameRoomService.leaveRoom(firstUserDto));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    assertEquals(FIRST_USER_ID, gameRoomOne.getFirstUser());
    verify(ticTacToeGameUserRepository, org.mockito.Mockito.never()).delete(any());
  }

  @Test
  void shouldUpdateGameRoom() {

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);

    TicTacToeGameRoom gameRoomOne = new TicTacToeGameRoom();
    gameRoomOne.setActive(true);
    gameRoomOne.setFirstUser(FIRST_USER);
    gameRoomOne.setFirstUserSymbol(FIRST_USER_SYMBOL_X);
    gameRoomOne.setGame(firstGame);
    gameRoomOne.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoomOne.setGameRoomName(ROOM_NAME);
    gameRoomOne.setGameTitle(GameTitle.TICTACTOE.name());
    gameRoomOne.setSecondUser(SECOND_USER);
    gameRoomOne.setSecondUserSymbol(SECOND_USER_SYMBOL_O);

    when(gameRoomRepository.findByIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID))
        .thenReturn(gameRoomOne);
    when(gameService.getGameForUpdate(firstGame.getId())).thenReturn(firstGame);

    gameRoomService.closeRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID, FIRST_USER);

    verify(gameRoomRepository).findByIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    verify(gameService).getGameForUpdate(firstGame.getId());

    assertFalse(gameRoomOne.isActive());
    assertEquals(FIRST_USER, firstGame.getWinnerUsername());
  }

  @Test
  void shouldNotFinalizeAnAlreadyClosedRoomTwice() {

    TicTacToeGameRoom closedRoom = new TicTacToeGameRoom();
    closedRoom.setActive(false);
    closedRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);

    when(gameRoomRepository.findByIdForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(closedRoom);

    gameRoomService.closeRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID, FIRST_USER);

    // GAME-11: a second close sees the room inactive and records no winner again.
    verify(gameService, org.mockito.Mockito.never()).getGameForUpdate(any());
    assertFalse(closedRoom.isActive());
  }

  @Test
  void testMarkReadyTransitionsWaitingRoomToReadyWhenBothPlayersAreReady() {

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGameRoomId("room-1");
    room.setFirstUser("user-1");
    room.setSecondUser("user-2");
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

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGameRoomId("room-1");
    room.setFirstUser("user-1");
    room.setRoomState(com.platform.common.room.RoomState.FINISHED);
    when(gameRoomRepository.findByGameRoomIdForUpdate("room-1")).thenReturn(room);

    org.junit.jupiter.api.Assertions.assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> gameRoomService.markReady("room-1", "user-1"));
  }
}
