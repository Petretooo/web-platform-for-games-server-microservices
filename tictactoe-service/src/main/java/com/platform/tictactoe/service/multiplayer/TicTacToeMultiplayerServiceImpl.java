package com.platform.tictactoe.service.multiplayer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.room.RoomState;
import com.platform.common.room.RoomStateMachine;
import com.platform.tictactoe.client.UserServiceClient;
import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.dto.User;
import com.platform.tictactoe.model.AcceptedMove;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.repository.acceptedmove.AcceptedMoveRepository;
import com.platform.tictactoe.rules.TicTacToeRules;
import com.platform.tictactoe.rules.TicTacToeRules.Outcome;
import com.platform.tictactoe.service.gameroom.TicTacToeGameRoomService;
import com.platform.tictactoe.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
// GAME-11: write transaction - a move mutates the board and may close the room, so the
// room is locked for the whole check-and-apply instead of being read read-only.
@Transactional
@RequiredArgsConstructor
public class TicTacToeMultiplayerServiceImpl implements TicTacToeMultiplayerService {

  private static final Logger log = LoggerFactory.getLogger(TicTacToeMultiplayerServiceImpl.class);

  /**
   * The room service loading the rooms and closing them with the winner.
   */
  private final TicTacToeGameRoomService gameRoomService;

  /**
   * The declarative client resolving the winner against the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The store of accepted moves for idempotency (GAME-14).
   */
  private final AcceptedMoveRepository acceptedMoveRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeResultDto validateTry(TicTacToeGameRoom room, TicTacToeDto message) {

    TicTacToeResultDto result = new TicTacToeResultDto();

    String senderId = message == null ? null : message.getSenderId();
    result.setSenderId(senderId);

    TicTacToeGameRoom persistedRoom = null;
    if (room != null) {
      try {
        // GAME-11: lock the room first, so concurrent moves serialize on the board
        // instead of both validating against the same pre-move state.
        persistedRoom = gameRoomService.getRoomForUpdate(room.getGameRoomId());
      } catch (EntityNotFoundException exception) {
        // Unknown room: persistedRoom stays null and the move is rejected below.
        if (log.isDebugEnabled()) {
          log.debug("Move rejected: unknown room {}", room.getGameRoomId(), exception);
        }
      }
    }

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

    result.setGameVersion(game.getVersion());
    result.setMoveId(message.getMoveId());

    // GAME-14: a retry of an already-accepted move returns the stored result
    // verbatim instead of re-validating (the square is now taken and the turn
    // has moved on) or applying the move twice.
    if (message.getMoveId() != null) {
      TicTacToeResultDto stored =
          findStoredResult(persistedRoom.getGameRoomId(), message.getMoveId());
      if (stored != null) {
        return stored;
      }
    }

    // GAME-14: a move played against a stale version is rejected with the
    // current version as resync metadata; the client re-reads the board
    // instead of overwriting a newer state.
    boolean staleVersion =
        message.getExpectedVersion() != null && message.getExpectedVersion() != game.getVersion();
    if (staleVersion) {
      result.setTryAgain(true);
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

    // GAME-14: every accepted move bumps the authoritative version.
    game.setVersion(game.getVersion() + 1);
    result.setGameVersion(game.getVersion());

    // GAME-13: the first accepted move starts the game.
    RoomState current = RoomStateMachine.stateOrCreated(persistedRoom.getRoomState());
    if (current == RoomState.WAITING || current == RoomState.READY) {
      persistedRoom.setRoomState(RoomStateMachine.transition(current, RoomState.RUNNING));
      persistedRoom.setActive(RoomStateMachine.isActive(persistedRoom.getRoomState()));
    }

    // The response carries the authoritative board so clients render server truth (and can
    // recover state after a reconnect).
    result.setSquares(TicTacToeRules.toSquares(game.getBoard()));
    result.setTryAgain(false);

    String competitorId = isFirstPlayer ? secondUserId : firstUserId;
    Outcome outcome = TicTacToeRules.evaluateSquares(result.getSquares());

    if (outcome.kind() == Outcome.OutcomeKind.WIN) {
      result.setWinnerId(senderId);
      result.setLoserId(competitorId);

      User winnerUser;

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

    // GAME-14: persist the accepted result so a retry with the same moveId
    // returns it instead of re-applying the move.
    if (message.getMoveId() != null) {
      storeResult(persistedRoom.getGameRoomId(), message, result);
    }

    return result;
  }

  private TicTacToeResultDto findStoredResult(String gameRoomId, String moveId) {

    return this.acceptedMoveRepository
        .findByGameRoomIdAndMoveId(gameRoomId, moveId)
        .flatMap(stored -> {
          try {
            return Optional.of(
                this.objectMapper.readValue(stored.getResultJson(), TicTacToeResultDto.class));
          } catch (JsonProcessingException exception) {
            // Unreadable stored result: fall through to normal validation,
            // where the version and board guards still apply.
            return Optional.empty();
          }
        })
        .orElse(null);
  }

  private void storeResult(String gameRoomId, TicTacToeDto message, TicTacToeResultDto result) {

    try {
      AcceptedMove accepted = new AcceptedMove();
      accepted.setGameRoomId(gameRoomId);
      accepted.setMoveId(message.getMoveId());
      accepted.setSenderId(message.getSenderId());
      accepted.setResultJson(this.objectMapper.writeValueAsString(result));
      accepted.setResultingVersion(result.getGameVersion());
      this.acceptedMoveRepository.save(accepted);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Could not persist accepted move result", exception);
    }
  }

  private boolean isRoomPlayer(String playerId, String senderId) {
    return playerId != null && playerId.equalsIgnoreCase(senderId);
  }
}
