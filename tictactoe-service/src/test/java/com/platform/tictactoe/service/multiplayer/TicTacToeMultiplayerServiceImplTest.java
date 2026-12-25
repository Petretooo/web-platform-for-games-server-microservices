package com.platform.tictactoe.service.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.client.UserServiceClient;
import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.dto.User;
import com.platform.tictactoe.model.AcceptedMove;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.repository.acceptedmove.AcceptedMoveRepository;
import com.platform.tictactoe.service.gameroom.TicTacToeGameRoomService;
import com.platform.tictactoe.util.GameTitle;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

class TicTacToeMultiplayerServiceImplTest {

  private static final String SECOND_PLAYER_SYMBOL_O = "O";
  private static final String FIRST_PLAYER_SYMBOL_X = "X";
  private static final String POSITION_SEVEN = "7";
  private static final String FIRST_USER_PASSWORD = "123456789";
  private static final String FIRST_USER_EMAIL = "first.user@gmail.com";
  private static final String SECOND_USER_ID = "second-user-id";
  private static final String FIRST_USER_ID = "first-user-id";
  private static final String SECOND_USER_SYMBOL_O = SECOND_PLAYER_SYMBOL_O;
  private static final String ROOM_NAME = "room-name";
  private static final String TIC_TAC_TOE_GAME_ROOM_ONE_ID = "tic-tac-toe-game-room-one";
  private static final String FIRST_USER_SYMBOL_X = FIRST_PLAYER_SYMBOL_X;
  private static final String FIRST_USER = "Peter";
  private static final String TIC_TAC_TOE_GAME__FIRST_ID = "tic-tac-toe-first-game-id";

  @Mock private TicTacToeGameRoomService gameRoomService;

  @Mock private UserServiceClient userServiceClient;

  @Mock private AcceptedMoveRepository acceptedMoveRepository;

  @InjectMocks private TicTacToeMultiplayerServiceImpl ticTacToeMultiplayerService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  void shouldCheckGame() {

    User firstUser = new User(FIRST_USER_ID, FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);

    TicTacToeGame firstGame = new TicTacToeGame();
    firstGame.setId(TIC_TAC_TOE_GAME__FIRST_ID);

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

    List<String> board =
        Arrays.asList(
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            null,
            null,
            null,
            null,
            null);

    TicTacToeDto tacToeDto = new TicTacToeDto();
    tacToeDto.setMessage(POSITION_SEVEN);
    tacToeDto.setSenderId(FIRST_USER_ID);
    tacToeDto.setSquares(board);

    TicTacToeResultDto ticTacToeResultDto = new TicTacToeResultDto();
    ticTacToeResultDto.setSenderId(FIRST_USER_ID);
    ticTacToeResultDto.setSquares(board);

    when(userServiceClient.findById("senderId")).thenReturn(firstUser);
    // P1 fix: validateTry now re-reads the room (and its server-side board)
    // from the DB instead of trusting the client-relayed room object.
    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoomOne);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoomOne, tacToeDto);

    List<String> checkedSquare = result.getSquares();

    assertEquals(checkedSquare.get(7), FIRST_PLAYER_SYMBOL_X);
  }

  @Test
  void shouldRejectMoveWhenItIsNotThePlayersTurn() {

    TicTacToeGame game = new TicTacToeGame(); // empty board -> X (first player) starts

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(SECOND_USER_ID); // second player tries to move first
    dto.setMessage("4");

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals(TicTacToeGame.EMPTY_BOARD, game.getBoard()); // nothing applied
  }

  @Test
  void shouldRejectMoveOnOccupiedSquare() {

    TicTacToeGame game = new TicTacToeGame();
    game.setBoard("X.O......"); // one mark each -> back to X (first player)

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("0"); // already taken per the SERVER-side board

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals("X.O......", game.getBoard()); // nothing applied
  }

  @Test
  void shouldRejectNonMemberMove() {

    TicTacToeGame game = new TicTacToeGame();

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId("intruder");
    dto.setMessage("0");

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals(TicTacToeGame.EMPTY_BOARD, game.getBoard()); // nothing applied
  }

  @Test
  void shouldRejectOutOfRangeSquareNine() {

    TicTacToeGame game = new TicTacToeGame(); // empty board -> X (first player) starts

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("9"); // single digit, but outside 0..8 - must not index the board

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals(TicTacToeGame.EMPTY_BOARD, game.getBoard()); // nothing applied
  }

  @Test
  void shouldRejectMalformedMovesWithoutChangingBoard() {

    String[] malformedMoves = {"-1", "", " ", "abc", "10", " 9 ", null};

    for (String malformedMove : malformedMoves) {
      TicTacToeGame game = new TicTacToeGame();
      game.setBoard("X.O......"); // one mark each -> back to X (first player)

      TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
      gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
      gameRoom.setFirstUser(FIRST_USER_ID);
      gameRoom.setSecondUser(SECOND_USER_ID);
      gameRoom.setGame(game);
      gameRoom.setActive(true);

      TicTacToeDto dto = new TicTacToeDto();
      dto.setSenderId(FIRST_USER_ID);
      dto.setMessage(malformedMove);

      when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

      TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

      assertTrue(result.isTryAgain(), "expected rejection for: " + malformedMove);
      assertEquals("X.O......", game.getBoard()); // nothing applied
    }
  }

  @Test
  void shouldRejectMoveInInactiveRoom() {

    TicTacToeGame game = new TicTacToeGame(); // empty board -> X (first player) starts

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setActive(false); // closed room

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("0");

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals(TicTacToeGame.EMPTY_BOARD, game.getBoard()); // nothing applied
  }

  @Test
  void shouldRejectMoveAfterGameCompleted() {

    TicTacToeGame game = new TicTacToeGame();
    game.setBoard("XXX......"); // winning line already on the board
    game.setWinnerUsername(FIRST_USER);

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(SECOND_USER_ID);
    dto.setMessage("3");

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals("XXX......", game.getBoard()); // nothing applied
  }

  @Test
  void shouldAcceptSquareEightWhenLegal() {

    TicTacToeGame game = new TicTacToeGame();
    game.setBoard("X.O......"); // one mark each -> back to X (first player)

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("8"); // last legal square

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertEquals("X.O.....X", game.getBoard());
    assertEquals(FIRST_PLAYER_SYMBOL_X, result.getSquares().get(8));
  }

  @Test
  void shouldReturnStoredResultForDuplicateMoveId() throws Exception {

    TicTacToeGame game = new TicTacToeGame();
    game.setBoard("X........");
    game.setVersion(1);

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeResultDto storedDto = new TicTacToeResultDto();
    storedDto.setSenderId(FIRST_USER_ID);
    storedDto.setMoveId("move-1");
    storedDto.setGameVersion(1);

    AcceptedMove stored = new AcceptedMove();
    stored.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    stored.setMoveId("move-1");
    stored.setResultJson(
        new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(storedDto));
    stored.setResultingVersion(1);

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);
    when(acceptedMoveRepository.findByGameRoomIdAndMoveId(TIC_TAC_TOE_GAME_ROOM_ONE_ID, "move-1"))
        .thenReturn(java.util.Optional.of(stored));

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("0"); // square already taken by the first submission
    dto.setMoveId("move-1");
    dto.setExpectedVersion(0L);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertEquals("move-1", result.getMoveId());
    assertEquals(1L, result.getGameVersion());
    assertEquals("X........", game.getBoard()); // not applied twice
    verify(acceptedMoveRepository, never()).save(any());
  }

  @Test
  void shouldRejectStaleExpectedVersionWithCurrentVersion() {

    TicTacToeGame game = new TicTacToeGame();
    game.setBoard("X.O......");
    game.setVersion(3);

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("2");
    dto.setMoveId("move-2");
    dto.setExpectedVersion(1L); // played against an older board

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals(3L, result.getGameVersion()); // resync metadata
    assertEquals("X.O......", game.getBoard()); // nothing applied
    verify(acceptedMoveRepository, never()).save(any());
  }

  @Test
  void shouldBumpVersionAndPersistAcceptedMove() {

    TicTacToeGame game = new TicTacToeGame();
    game.setVersion(2);

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();
    gameRoom.setGameRoomId(TIC_TAC_TOE_GAME_ROOM_ONE_ID);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    TicTacToeDto dto = new TicTacToeDto();
    dto.setSenderId(FIRST_USER_ID);
    dto.setMessage("4");
    dto.setMoveId("move-3");
    dto.setExpectedVersion(2L);

    when(gameRoomService.getRoomForUpdate(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.validateTry(gameRoom, dto);

    assertEquals(3L, game.getVersion());
    assertEquals(3L, result.getGameVersion());
    assertEquals("move-3", result.getMoveId());
    verify(acceptedMoveRepository).save(any(AcceptedMove.class));
  }
}
