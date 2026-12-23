package com.platform.dotsandboxes.multiplayer.service;

import com.platform.dotsandboxes.multiplayer.client.DotsAndBoxesGameServiceClient;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesTryDto;
import com.platform.dotsandboxes.multiplayer.dto.LobbyDto;
import com.platform.dotsandboxes.multiplayer.model.GameRoom;
import com.platform.dotsandboxes.multiplayer.util.DotsAndBoxesServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * The multiplayer operations over REST: rooms and game checks live in the dots-and-boxes game
 * service, so this implementation calls it through the declarative
 * {@link DotsAndBoxesGameServiceClient} and applies the lobby slot rules locally.
 */
@Service
@RequiredArgsConstructor
public class MultiplayerDotsAndBoxesServiceImpl implements MultiplayerDotsAndBoxesService {

  /**
   * The lobby status a client sends to join a room.
   */
  static final String LOBBY_STATUS_JOIN = "JOIN";

  /**
   * The lobby status a client sends to mark itself ready.
   */
  static final String LOBBY_STATUS_READY = "READY";

  /**
   * The declarative client calling the dots-and-boxes game service.
   */
  private final DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient;

  /**
   * {@inheritDoc}
   */
  @Override
  public DotsAndBoxesResultDto processTry(String gameRoomId, DotsAndBoxesDto message) {
    GameRoom room = fetchRoom(gameRoomId);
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

  private GameRoom fetchRoom(String gameRoomId) {
    try {
      return dotsAndBoxesGameServiceClient.findRoom(gameRoomId);
    } catch (RestClientException exception) {
      throw new DotsAndBoxesServiceException(exception.getMessage(), exception);
    }
  }

  private DotsAndBoxesResultDto resultWithoutTry(GameRoom room) {

    DotsAndBoxesResultDto resultsDto = new DotsAndBoxesResultDto();
    resultsDto.setSenderId(room.getFirstUser());
    return resultsDto;
  }

  private DotsAndBoxesResultDto validateTry(
      String gameRoomId, GameRoom room, DotsAndBoxesDto message) {

    DotsAndBoxesTryDto tryDto = new DotsAndBoxesTryDto();
    tryDto.setRoom(room);
    tryDto.setMessage(message);

    try {
      return dotsAndBoxesGameServiceClient.validateTry(gameRoomId, tryDto);
    } catch (RestClientException exception) {
      throw new DotsAndBoxesServiceException(exception.getMessage(), exception);
    }
  }

  private void assignJoinSlot(LobbyDto message) {

    String senderUsername = message.getSenderUsername();
    boolean senderUsernamePresent = senderUsername != null;
    if (!senderUsernamePresent) {
      return;
    }

    boolean senderIsFirstUser = senderUsername.equalsIgnoreCase(message.getFirstUserUsername());
    if (senderIsFirstUser) {
      // Re-join (e.g. reconnect): refresh the sender's own slot status.
      message.setFirstUserStatus(message.getSenderStatus());
      return;
    }

    boolean senderIsSecondUser = senderUsername.equalsIgnoreCase(message.getSecondUserUsername());
    if (senderIsSecondUser) {
      message.setSecondUserStatus(message.getSenderStatus());
      return;
    }

    boolean firstSlotFree = isSlotFree(message.getFirstUserUsername());
    if (firstSlotFree) {
      message.setFirstUserUsername(senderUsername);
      message.setFirstUserStatus(message.getSenderStatus());
      return;
    }

    boolean secondSlotFree = isSlotFree(message.getSecondUserUsername());
    if (secondSlotFree) {
      message.setSecondUserUsername(senderUsername);
      message.setSecondUserStatus(message.getSenderStatus());
      return;
    }
    // The room is already full: the join is ignored.
  }

  private void assignReadySlot(LobbyDto message) {

    String senderUsername = message.getSenderUsername();
    boolean senderUsernamePresent = senderUsername != null;
    if (!senderUsernamePresent) {
      return;
    }

    boolean senderIsFirstUser = senderUsername.equalsIgnoreCase(message.getFirstUserUsername());
    if (senderIsFirstUser) {
      message.setFirstUserStatus(message.getSenderStatus());
      return;
    }

    boolean senderIsSecondUser = senderUsername.equalsIgnoreCase(message.getSecondUserUsername());
    if (senderIsSecondUser) {
      message.setSecondUserStatus(message.getSenderStatus());
    }
  }

  private boolean isSlotFree(String slotUsername) {
    return slotUsername == null || slotUsername.isBlank();
  }
}
