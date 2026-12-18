package tictactoe.service.multiplayer;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import tictactoe.dto.TicTacToeDto;
import tictactoe.dto.TicTacToeResultDto;
import tictactoe.dto.User;
import tictactoe.model.TicTacToeGame;
import tictactoe.model.TicTacToeGameRoom;
import tictactoe.service.gameroom.TicTacToeGameRoomService;
import tictactoe.utils.UserServiceException;

/**
 * The multiplayer game check, enforced against the server-side truth: the room and its board are
 * re-read from the database, the turn is derived from the server-side board, and only a valid move
 * is applied. The client-relayed room object is only used to identify which room to load.
 */
@Service
@Transactional
public class TicTacToeMultiplayerServiceImpl implements TicTacToeMultiplayerService {

  /**
   * The user-service endpoint resolving the winner by id. Wire contract: the api-gateway routes
   * this path; it must not change.
   */
  static final String USER_URL = "http://user-service/api/v1/users/id/{id}";

  /**
   * The number of squares of the tic-tac-toe board.
   */
  private static final int BOARD_SIZE = 9;

  /**
   * The mark of an empty square on the board string.
   */
  private static final char EMPTY_SQUARE = '.';

  /**
   * The mark the first player of a room plays.
   */
  private static final char FIRST_PLAYER_MARK = 'X';

  /**
   * The mark the second player of a room plays.
   */
  private static final char SECOND_PLAYER_MARK = 'O';

  /**
   * The pattern a valid move must match: a single digit.
   */
  private static final String SQUARE_PATTERN = "\\d";

  /**
   * The eight winning lines of the board as square indices.
   */
  private static final int[][] WINNER_LINES = {
    {0, 1, 2},
    {3, 4, 5},
    {6, 7, 8},
    {0, 3, 6},
    {1, 4, 7},
    {2, 5, 8},
    {0, 4, 8},
    {2, 4, 6}
  };

  /**
   * The room service loading the rooms and closing them with the winner.
   */
  private final TicTacToeGameRoomService gameRoomService;

  /**
   * The load-balanced template resolving the winner against the user service.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the multiplayer service over the room service and the user-service template.
   *
   * @param gameRoomService the room service loading the rooms and closing them with the winner
   * @param restTemplate the template resolving the winner against the user service
   */
  public TicTacToeMultiplayerServiceImpl(
      TicTacToeGameRoomService gameRoomService, RestTemplate restTemplate) {

    this.gameRoomService = gameRoomService;
    this.restTemplate = restTemplate;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeResultDto checkGame(TicTacToeGameRoom room, TicTacToeDto message) {

    TicTacToeResultDto result = new TicTacToeResultDto();

    String senderId = message == null ? null : message.getSenderId();
    result.setSenderId(senderId);

    TicTacToeGameRoom persistedRoom =
        room == null ? null : gameRoomService.getGameRoom(room.getGameRoomId());

    boolean roomOrMessageMissing = persistedRoom == null || message == null;
    if (roomOrMessageMissing) {
      result.setTryAgain(true); // unknown room or empty payload - move rejected
      return result;
    }

    String firstUserId = persistedRoom.getFirstUser();
    String secondUserId = persistedRoom.getSecondUser();

    boolean senderIsStranger =
        !isRoomPlayer(firstUserId, senderId) && !isRoomPlayer(secondUserId, senderId);
    if (senderIsStranger) {
      result.setTryAgain(true); // not a member of this room - move rejected
      return result;
    }

    boolean roomNotFull = firstUserId == null || secondUserId == null;
    if (roomNotFull) {
      result.setTryAgain(true); // room not full yet - move rejected
      return result;
    }

    TicTacToeGame game = persistedRoom.getGame();

    boolean gameOrBoardMissing =
        game == null || game.getBoard() == null || game.getBoard().length() != BOARD_SIZE;
    if (gameOrBoardMissing) {
      result.setTryAgain(true); // game/board unavailable - move rejected
      return result;
    }

    // P1 fix: turn enforcement. X (the first player, per the X/O symbols assigned at room
    // creation) always starts and turns alternate; the expected player is derived from the
    // SERVER-side board, so it cannot be gamed by the client.
    long xCount = countMark(game.getBoard(), FIRST_PLAYER_MARK);
    long oCount = countMark(game.getBoard(), SECOND_PLAYER_MARK);
    boolean isFirstPlayer = senderId.equalsIgnoreCase(firstUserId);
    String expectedPlayerId = (xCount == oCount) ? firstUserId : secondUserId;

    boolean notSendersTurn = !expectedPlayerId.equalsIgnoreCase(senderId);
    if (notSendersTurn) {
      result.setTryAgain(true); // not this player's turn - move rejected
      return result;
    }

    String rawSquare = message.getMessage();

    boolean malformedMove = rawSquare == null || !rawSquare.trim().matches(SQUARE_PATTERN);
    if (malformedMove) {
      result.setTryAgain(true); // malformed move - move rejected
      return result;
    }

    int squareIndex = Integer.parseInt(rawSquare.trim());

    char[] board = game.getBoard().toCharArray();

    boolean squareTaken = board[squareIndex] != EMPTY_SQUARE;
    if (squareTaken) {
      result.setTryAgain(true); // square already taken (server-side truth)
      return result;
    }

    board[squareIndex] = isFirstPlayer ? FIRST_PLAYER_MARK : SECOND_PLAYER_MARK;
    game.setBoard(new String(board)); // persisted via dirty checking

    // The response carries the authoritative board so clients render server truth (and can
    // recover state after a reconnect).
    result.setSquares(toSquares(game.getBoard()));
    result.setTryAgain(false);

    String competitorId = isFirstPlayer ? secondUserId : firstUserId;

    result = checkWinner(result, senderId, competitorId);

    boolean gameWon = result.getWinnerId() != null && result.getLoserId() != null;
    if (gameWon) {

      User winnerUser = null;

      try {
        winnerUser = this.restTemplate.getForObject(USER_URL, User.class, senderId);
      } catch (Exception exception) {
        throw new UserServiceException(exception.getMessage());
      }

      // P0 fix: null-guard - user-service returns an empty 200 for unknown ids.
      boolean winnerUserPresent = winnerUser != null;
      if (winnerUserPresent) {
        this.gameRoomService.updateGameRoom(
            persistedRoom.getGameRoomId(), winnerUser.getUsername());
      }
    }

    boolean gameDrawn = result.isDraw();
    if (gameDrawn) {
      this.gameRoomService.updateGameRoom(persistedRoom.getGameRoomId(), null);
    }

    return result;
  }

  /**
   * Checks whether a player is one of the two players of a room.
   *
   * @param playerId the user id occupying the room slot, if any
   * @param senderId the user id of the sender to check
   * @return true when the sender plays in the room
   */
  private boolean isRoomPlayer(String playerId, String senderId) {

    boolean slotTaken = playerId != null;
    boolean samePlayer = slotTaken && playerId.equalsIgnoreCase(senderId);
    return samePlayer;
  }

  /**
   * Counts how often a mark occurs on the board string.
   *
   * @param board the board to count the marks on
   * @param mark the mark to count
   * @return the number of occurrences of the mark
   */
  private long countMark(String board, char mark) {

    long count = 0;
    for (char squareMark : board.toCharArray()) {
      boolean markMatches = squareMark == mark;
      if (markMatches) {
        count++;
      }
    }
    return count;
  }

  /**
   * Renders the board string as the wire squares list: empty squares become null entries.
   *
   * @param board the board to render
   * @return the squares list carrying the mark of every square
   */
  private List<String> toSquares(String board) {

    List<String> squares = new ArrayList<>(board.length());
    for (char squareMark : board.toCharArray()) {
      boolean squareEmpty = squareMark == EMPTY_SQUARE;
      String square = squareEmpty ? null : String.valueOf(squareMark);
      squares.add(square);
    }
    return squares;
  }

  /**
   * Checks the rendered board for a completed winning line and for a full board, and records the
   * winner and the loser or the draw on the result.
   *
   * @param result the result of the checked move
   * @param senderId the user id of the player who played the move
   * @param competitorId the user id of the opposing player
   * @return the result with the winner, the loser or the draw recorded
   */
  TicTacToeResultDto checkWinner(TicTacToeResultDto result, String senderId, String competitorId) {

    List<String> board = result.getSquares();

    for (int[] winnerPositions : WINNER_LINES) {
      boolean lineComplete =
          checkLine(board, winnerPositions, 0, 1)
              && checkLine(board, winnerPositions, 0, 2)
              && checkLine(board, winnerPositions, 1, 2);
      if (lineComplete) {
        result.setWinnerId(senderId);
        result.setLoserId(competitorId);
      }
    }

    boolean boardFull = checkDraw(board);
    if (boardFull) {
      result.setDraw(true);
    }

    return result;
  }

  /**
   * Checks whether two positions of a winning line carry the same, non-empty mark.
   *
   * @param board the rendered board to check
   * @param winnerPositions the indices of the winning line
   * @param firstPosition the index of the first position within the line
   * @param secondPosition the index of the second position within the line
   * @return true when both positions carry the same mark
   */
  boolean checkLine(
      List<String> board, int[] winnerPositions, int firstPosition, int secondPosition) {

    String firstSquare = board.get(winnerPositions[firstPosition]);
    String secondSquare = board.get(winnerPositions[secondPosition]);
    boolean bothFilled = firstSquare != null && secondSquare != null;
    boolean sameMark = bothFilled && firstSquare.equalsIgnoreCase(secondSquare);
    return sameMark;
  }

  /**
   * Checks whether every square of the rendered board is filled.
   *
   * @param board the rendered board to check
   * @return true when no square is empty
   */
  boolean checkDraw(List<String> board) {

    return board.stream().allMatch(square -> square != null);
  }
}
