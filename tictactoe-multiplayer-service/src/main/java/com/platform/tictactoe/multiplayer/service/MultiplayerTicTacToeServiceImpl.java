package com.platform.tictactoe.multiplayer.service;

import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import com.platform.tictactoe.multiplayer.dto.LobbyDto;
import com.platform.tictactoe.multiplayer.dto.PlayerCommand;
import com.platform.tictactoe.multiplayer.dto.TicTacToeDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeTryDto;
import com.platform.tictactoe.multiplayer.dto.User;
import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import com.platform.tictactoe.multiplayer.util.TicTacToeServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * The multiplayer operations over REST: rooms and game checks live in the tictactoe game service,
 * so this implementation calls it through the declarative {@link TicTacToeGameServiceClient}.
 * Lobby events (GAME-13) are applied against the persisted room state there, and the broadcast
 * is rebuilt from the server-side room instead of echoing client-supplied slot payloads.
 */
@Service
@RequiredArgsConstructor
public class MultiplayerTicTacToeServiceImpl implements MultiplayerTicTacToeService {

  /**
   * The lobby status a client sends to join a room.
   */
  static final String LOBBY_STATUS_JOIN = "JOIN";

  /**
   * The lobby status a client sends to mark itself ready.
   */
  static final String LOBBY_STATUS_READY = "READY";

  /**
   * The declarative client calling the tictactoe game service.
   */
  private final TicTacToeGameServiceClient ticTacToeGameServiceClient;

  /**
   * The declarative client resolving usernames and ids against the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeResultDto processTry(String gameRoomId, TicTacToeDto message) {
    TicTacToeGameRoom room = fetchRoom(gameRoomId);
    return message.getMessage() == null
        ? resultWithoutTry(room)
        : validateTry(gameRoomId, room, message);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public LobbyDto assignLobbySlot(String gameRoomId, LobbyDto message) {

    String status =
        message.getSenderStatus() == null
            ? null
            : message.getSenderStatus().toUpperCase(java.util.Locale.ROOT);
    String senderUsername = message.getSenderUsername();
    if (senderUsername == null) {
      return buildLobby(fetchRoom(gameRoomId), senderUsername, status);
    }

    String userId = resolveUserId(senderUsername);
    if (userId == null) {
      return buildLobby(fetchRoom(gameRoomId), senderUsername, status);
    }

    if (LOBBY_STATUS_JOIN.equals(status)) {
      try {
        return buildLobby(
            ticTacToeGameServiceClient.joinRoom(gameRoomId, new PlayerCommand(userId)),
            senderUsername,
            status);
      } catch (RestClientException exception) {
        // RT-04: a lost join race (full room, concurrent seat) must still
        // converge - broadcast the persisted room instead of erroring.
        return buildLobby(fetchRoom(gameRoomId), senderUsername, status);
      }
    }

    if (LOBBY_STATUS_READY.equals(status)) {
      try {
        ticTacToeGameServiceClient.markReady(gameRoomId, new PlayerCommand(userId));
      } catch (RestClientException exception) {
        // RT-04: a rejected readiness (terminal room, concurrent change)
        // still converges on the persisted room state.
        return buildLobby(fetchRoom(gameRoomId), senderUsername, status);
      }
      return buildLobby(fetchRoom(gameRoomId), senderUsername, status);
    }

    // Unknown status: re-read the room so a reconnect restores the persisted lobby state.
    return buildLobby(fetchRoom(gameRoomId), senderUsername, status);
  }

  private TicTacToeGameRoom fetchRoom(String gameRoomId) {
    try {
      return ticTacToeGameServiceClient.findRoom(gameRoomId);
    } catch (RestClientException exception) {
      throw new TicTacToeServiceException(exception.getMessage(), exception);
    }
  }

  private TicTacToeResultDto resultWithoutTry(TicTacToeGameRoom room) {

    TicTacToeResultDto resultsDto = new TicTacToeResultDto();
    resultsDto.setSenderId(room.getFirstUser());
    return resultsDto;
  }

  private TicTacToeResultDto validateTry(
      String gameRoomId, TicTacToeGameRoom room, TicTacToeDto message) {

    TicTacToeTryDto tryDto = new TicTacToeTryDto();
    tryDto.setRoom(room);
    tryDto.setMessage(message);

    try {
      return ticTacToeGameServiceClient.validateTry(gameRoomId, tryDto);
    } catch (RestClientException exception) {
      throw new TicTacToeServiceException(exception.getMessage(), exception);
    }
  }

  private LobbyDto buildLobby(TicTacToeGameRoom room, String senderUsername, String status) {

    LobbyDto lobby = new LobbyDto();
    lobby.setSenderUsername(senderUsername);
    lobby.setSenderStatus(status);
    if (room != null) {
      lobby.setFirstUserUsername(usernameOf(room.getFirstUser()));
      lobby.setFirstUserStatus(
          room.getFirstUser() == null ? null : slotStatus(room.isFirstUserReady()));
      lobby.setSecondUserUsername(usernameOf(room.getSecondUser()));
      lobby.setSecondUserStatus(
          room.getSecondUser() == null ? null : slotStatus(room.isSecondUserReady()));
    }
    return lobby;
  }

  private String slotStatus(boolean ready) {

    return ready ? LOBBY_STATUS_READY : LOBBY_STATUS_JOIN;
  }

  private String usernameOf(String userId) {

    if (userId == null) {
      return null;
    }
    try {
      User resolved = userServiceClient.findById(userId);
      return resolved == null ? null : resolved.getUsername();
    } catch (RestClientException exception) {
      throw new TicTacToeServiceException(exception.getMessage(), exception);
    }
  }

  private String resolveUserId(String username) {

    try {
      User user = userServiceClient.findByUsername(username);
      return user == null ? null : user.getUserId();
    } catch (RestClientException exception) {
      throw new TicTacToeServiceException(exception.getMessage(), exception);
    }
  }
}
