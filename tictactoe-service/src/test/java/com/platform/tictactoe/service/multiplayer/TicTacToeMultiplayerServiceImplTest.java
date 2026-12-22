package com.platform.tictactoe.service.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.client.UserServiceClient;
import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.dto.User;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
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
    // P1 fix: checkGame now re-reads the room (and its server-side board)
    // from the DB instead of trusting the client-relayed room object.
    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoomOne);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoomOne, tacToeDto);

    List<String> checkedSquare = result.getSquares();

    assertEquals(checkedSquare.get(7), FIRST_PLAYER_SYMBOL_X);
  }

  @Test
  void shouldCheckWinner() {

    TicTacToeResultDto tictactoe = new TicTacToeResultDto();

    tictactoe.setSquares(
        Arrays.asList(
            FIRST_PLAYER_SYMBOL_X,
            FIRST_PLAYER_SYMBOL_X,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            SECOND_PLAYER_SYMBOL_O,
            null,
            null,
            null,
            null));

    TicTacToeResultDto result =
        ticTacToeMultiplayerService.checkWinner(tictactoe, FIRST_USER_ID, SECOND_USER_ID);

    assertEquals(FIRST_USER_ID, result.getWinnerId());
    assertEquals(SECOND_USER_ID, result.getLoserId());
  }

  @Test
  void shouldCheckLine() {

    List<String> board =
        Arrays.asList(
            FIRST_PLAYER_SYMBOL_X,
            FIRST_PLAYER_SYMBOL_X,
            FIRST_PLAYER_SYMBOL_X,
            null,
            null,
            null,
            null,
            null,
            null);

    int[] winnerPositions = {0, 1, 2};

    boolean result = ticTacToeMultiplayerService.checkLine(board, winnerPositions, 0, 1);

    assertTrue(result);
  }

  @Test
  void shouldCheckDraw() {

    List<String> board =
        Arrays.asList(
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O);

    boolean isDraw = ticTacToeMultiplayerService.checkDraw(board);

    assertTrue(isDraw);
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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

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

      when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

      TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

    assertTrue(result.isTryAgain());
    assertEquals("XXX......", game.getBoard()); // nothing applied
  }

  @Test
  void shouldYieldWinOnlyOnNinthMoveWin() {

    TicTacToeResultDto tictactoe = new TicTacToeResultDto();
    // Full board, top row completed by the final move.
    tictactoe.setSquares(
        Arrays.asList(
            FIRST_PLAYER_SYMBOL_X,
            FIRST_PLAYER_SYMBOL_X,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O));

    TicTacToeResultDto result =
        ticTacToeMultiplayerService.checkWinner(tictactoe, FIRST_USER_ID, SECOND_USER_ID);

    assertEquals(FIRST_USER_ID, result.getWinnerId());
    assertEquals(SECOND_USER_ID, result.getLoserId());
    assertEquals(false, result.isDraw());
  }

  @Test
  void shouldYieldDrawOnlyOnFullBoardWithoutWinner() {

    TicTacToeResultDto tictactoe = new TicTacToeResultDto();
    tictactoe.setSquares(
        Arrays.asList(
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O,
            SECOND_PLAYER_SYMBOL_O,
            FIRST_PLAYER_SYMBOL_X,
            SECOND_PLAYER_SYMBOL_O));

    TicTacToeResultDto result =
        ticTacToeMultiplayerService.checkWinner(tictactoe, FIRST_USER_ID, SECOND_USER_ID);

    assertEquals(null, result.getWinnerId());
    assertEquals(null, result.getLoserId());
    assertEquals(true, result.isDraw());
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

    when(gameRoomService.getGameRoom(TIC_TAC_TOE_GAME_ROOM_ONE_ID)).thenReturn(gameRoom);

    TicTacToeResultDto result = ticTacToeMultiplayerService.checkGame(gameRoom, dto);

    assertEquals("X.O.....X", game.getBoard());
    assertEquals(FIRST_PLAYER_SYMBOL_X, result.getSquares().get(8));
  }
}
