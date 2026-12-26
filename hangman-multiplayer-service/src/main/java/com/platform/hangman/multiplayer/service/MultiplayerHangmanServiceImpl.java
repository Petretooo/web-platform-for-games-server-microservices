package com.platform.hangman.multiplayer.service;

import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import com.platform.hangman.multiplayer.client.UserServiceClient;
import com.platform.hangman.multiplayer.dto.GameRoomDto;
import com.platform.hangman.multiplayer.dto.GameRoomInfoDto;
import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import com.platform.hangman.multiplayer.dto.GameRoomTryDto;
import com.platform.hangman.multiplayer.dto.LobbyDto;
import com.platform.hangman.multiplayer.dto.PlayerCommand;
import com.platform.hangman.multiplayer.dto.RoomUserDto;
import com.platform.hangman.multiplayer.dto.User;
import com.platform.hangman.multiplayer.util.HangmanServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * The multiplayer operations over REST: rooms and game checks live in the hangman game service,
 * so this implementation calls it through the declarative {@link HangmanGameServiceClient}.
 * Lobby events (GAME-13) are applied against the persisted room state there, and the broadcast
 * is rebuilt from the server-side room instead of echoing client-supplied slot payloads.
 */
@Service
@RequiredArgsConstructor
public class MultiplayerHangmanServiceImpl implements MultiplayerHangmanService {

  /**
   * The lobby status a client sends to join a room.
   */
  static final String LOBBY_STATUS_JOIN = "JOIN";

  /**
   * The lobby status a client sends to mark itself ready.
   */
  static final String LOBBY_STATUS_READY = "READY";

  /**
   * The declarative client calling the hangman game service.
   */
  private final HangmanGameServiceClient hangmanGameServiceClient;

  /**
   * The declarative client resolving usernames and ids against the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * {@inheritDoc}
   */
  @Override
  public GameRoomResultsDto processTry(String gameRoomId, GameRoomTryDto message) {
    // A lobby-only message is answered with an empty result without calling the game service.
    if (message.getMessage() == null) {
      return new GameRoomResultsDto();
    }
    return validateTry(gameRoomId, fetchRoom(gameRoomId), message);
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
            hangmanGameServiceClient.joinRoom(gameRoomId, new PlayerCommand(userId)),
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
        hangmanGameServiceClient.markReady(gameRoomId, new PlayerCommand(userId));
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

  private GameRoomInfoDto fetchRoom(String gameRoomId) {
    try {
      return hangmanGameServiceClient.findRoom(gameRoomId);
    } catch (RestClientException exception) {
      throw new HangmanServiceException(exception.getMessage(), exception);
    }
  }

  private GameRoomResultsDto validateTry(
      String gameRoomId, GameRoomInfoDto room, GameRoomTryDto message) {

    GameRoomDto gameRoomDto = new GameRoomDto();
    gameRoomDto.setGameRoomInfoDto(room);
    gameRoomDto.setGameRoomTryDto(message);

    try {
      return hangmanGameServiceClient.validateTry(gameRoomId, gameRoomDto);
    } catch (RestClientException exception) {
      throw new HangmanServiceException(exception.getMessage(), exception);
    }
  }

  private LobbyDto buildLobby(GameRoomInfoDto room, String senderUsername, String status) {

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

  private String usernameOf(RoomUserDto user) {

    if (user == null || user.getUserId() == null) {
      return null;
    }
    try {
      User resolved = userServiceClient.findById(user.getUserId());
      return resolved == null ? null : resolved.getUsername();
    } catch (RestClientException exception) {
      throw new HangmanServiceException(exception.getMessage(), exception);
    }
  }

  private String resolveUserId(String username) {

    try {
      User user = userServiceClient.findByUsername(username);
      return user == null ? null : user.getUserId();
    } catch (RestClientException exception) {
      throw new HangmanServiceException(exception.getMessage(), exception);
    }
  }
}
