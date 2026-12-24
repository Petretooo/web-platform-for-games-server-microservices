package com.platform.tictactoe.service.multiplayer;

import com.platform.tictactoe.client.UserServiceClient;
import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.dto.User;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.rules.TicTacToeRules;
import com.platform.tictactoe.rules.TicTacToeRules.Outcome;
import com.platform.tictactoe.service.gameroom.TicTacToeGameRoomService;
import com.platform.tictactoe.util.UserServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

/**
 * The multiplayer game check, enforced against the server-side truth: the room and its board are
 * re-read from the database, the turn is derived from the server-side board, and only a valid move
 * is applied. The client-relayed room object is only used to identify which room to load. The
 * pure board rules live in {@link TicTacToeRules}; this class only orchestrates loading the room,
 * applying a validated move and closing the room.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TicTacToeMultiplayerServiceImpl implements TicTacToeMultiplayerService {

  /**
   * The room service loading the rooms and closing them with the winner.
   */
  private final TicTacToeGameRoomService gameRoomService;

  /**
   * The declarative client resolving the winner against the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeResultDto validateTry(TicTacToeGameRoom room, TicTacToeDto message) {

    TicTacToeResultDto result = new TicTacToeResultDto();

    String senderId = message == null ? null : message.getSenderId();
    result.setSenderId(senderId);

    TicTacToeGameRoom persistedRoom =
        room == null ? null : gameRoomService.getRoom(room.getGameRoomId());

    boolean roomOrMessageMissing = persistedRoom == null || message == null;
    if (roomOrMessageMissing) {
      result.setTryAgain(true); // unknown room or empty payload - move rejected
      return result;
    }

    boolean roomInactive = !persistedRoom.isActive();
    if (roomInactive) {
      result.setTryAgain(true); // room closed (won, drawn, abandoned or expired) - rejected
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
        game == null
            || game.getBoard() == null
            || game.getBoard().length() != TicTacToeRules.BOARD_SIZE;
    if (gameOrBoardMissing) {
      result.setTryAgain(true); // game/board unavailable - move rejected
      return result;
    }

    boolean gameCompleted = TicTacToeRules.isTerminal(game.getBoard(), game.getWinnerUsername());
    if (gameCompleted) {
      result.setTryAgain(true); // terminal result already recorded - move rejected
      return result;
    }

    // P1 fix: turn enforcement. X (the first player, per the X/O symbols assigned at room
    // creation) always starts and turns alternate; the expected player is derived from the
    // SERVER-side board, so it cannot be gamed by the client.
    boolean isFirstPlayer = senderId.equalsIgnoreCase(firstUserId);
    String expectedPlayerId =
        TicTacToeRules.expectedPlayerId(game.getBoard(), firstUserId, secondUserId);

    boolean notSendersTurn = !expectedPlayerId.equalsIgnoreCase(senderId);
    if (notSendersTurn) {
      result.setTryAgain(true); // not this player's turn - move rejected
      return result;
    }

    String rawSquare = message.getMessage();

    boolean malformedMove = !TicTacToeRules.isValidSquare(rawSquare);
    if (malformedMove) {
      result.setTryAgain(true); // malformed move - move rejected
      return result;
    }

    int squareIndex = Integer.parseInt(rawSquare.trim());

    boolean squareTaken = game.getBoard().charAt(squareIndex) != TicTacToeRules.EMPTY_SQUARE;
    if (squareTaken) {
      result.setTryAgain(true); // square already taken (server-side truth)
      return result;
    }

    char mark =
        isFirstPlayer ? TicTacToeRules.FIRST_PLAYER_MARK : TicTacToeRules.SECOND_PLAYER_MARK;
    game.setBoard(TicTacToeRules.applyMove(game.getBoard(), squareIndex, mark)); // dirty checking

    // The response carries the authoritative board so clients render server truth (and can
    // recover state after a reconnect).
    result.setSquares(TicTacToeRules.toSquares(game.getBoard()));
    result.setTryAgain(false);

    String competitorId = isFirstPlayer ? secondUserId : firstUserId;
    Outcome outcome = TicTacToeRules.evaluateSquares(result.getSquares());

    if (outcome.kind() == Outcome.OutcomeKind.WIN) {
      result.setWinnerId(senderId);
      result.setLoserId(competitorId);

      User winnerUser = null;

      try {
        winnerUser = userServiceClient.findById(senderId);
      } catch (RestClientException exception) {
        throw new UserServiceException(exception.getMessage(), exception);
      }

      // P0 fix: null-guard - user-service returns an empty 200 for unknown ids.
      boolean winnerUserPresent = winnerUser != null;
      if (winnerUserPresent) {
        this.gameRoomService.closeRoom(persistedRoom.getGameRoomId(), winnerUser.getUsername());
      }
    }

    if (outcome.kind() == Outcome.OutcomeKind.DRAW) {
      result.setDraw(true);
      this.gameRoomService.closeRoom(persistedRoom.getGameRoomId(), null);
    }

    return result;
  }

  private boolean isRoomPlayer(String playerId, String senderId) {
    return playerId != null && playerId.equalsIgnoreCase(senderId);
  }
}
