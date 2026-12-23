package com.platform.tictactoe.multiplayer.service;

import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.dto.LobbyDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeTryDto;
import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import com.platform.tictactoe.multiplayer.util.TicTacToeServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * The multiplayer operations over REST: rooms and game checks live in the tictactoe game service,
 * so this implementation calls it through the declarative {@link TicTacToeGameServiceClient} and
 * applies the lobby slot rules locally.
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
  public LobbyDto assignLobbySlot(LobbyDto message) {
    // Switch expression on the normalized status; unknown/null statuses are ignored.
    switch (message.getSenderStatus() == null ? null : message.getSenderStatus().toUpperCase()) {
      case LOBBY_STATUS_JOIN -> assignJoinSlot(message);
      case LOBBY_STATUS_READY -> assignReadySlot(message);
      default -> {
        // Unknown status: leave the lobby untouched.
      }
    }
    return message;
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

  private void assignJoinSlot(LobbyDto message) {
    String senderUsername = message.getSenderUsername();
    if (senderUsername == null) {
      return;
    }
    if (senderUsername.equalsIgnoreCase(message.getFirstUserUsername())) {
      // Re-join (e.g. reconnect): refresh the sender's own slot status.
      message.setFirstUserStatus(message.getSenderStatus());
    } else if (senderUsername.equalsIgnoreCase(message.getSecondUserUsername())) {
      message.setSecondUserStatus(message.getSenderStatus());
    } else if (isSlotFree(message.getFirstUserUsername())) {
      message.setFirstUserUsername(senderUsername);
      message.setFirstUserStatus(message.getSenderStatus());
    } else if (isSlotFree(message.getSecondUserUsername())) {
      message.setSecondUserUsername(senderUsername);
      message.setSecondUserStatus(message.getSenderStatus());
    }
    // Otherwise the room is already full: the join is ignored.
  }

  private void assignReadySlot(LobbyDto message) {
    String senderUsername = message.getSenderUsername();
    if (senderUsername == null) {
      return;
    }
    if (senderUsername.equalsIgnoreCase(message.getFirstUserUsername())) {
      message.setFirstUserStatus(message.getSenderStatus());
    } else if (senderUsername.equalsIgnoreCase(message.getSecondUserUsername())) {
      message.setSecondUserStatus(message.getSenderStatus());
    }
  }

  private boolean isSlotFree(String slotUsername) {
    return slotUsername == null || slotUsername.isBlank();
  }
}
