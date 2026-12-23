package com.platform.hangman.multiplayer.service;

import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import com.platform.hangman.multiplayer.dto.GameRoomDto;
import com.platform.hangman.multiplayer.dto.GameRoomInfoDto;
import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import com.platform.hangman.multiplayer.dto.GameRoomTryDto;
import com.platform.hangman.multiplayer.dto.LobbyDto;
import com.platform.hangman.multiplayer.util.HangmanServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * The multiplayer operations over REST: rooms and game checks live in the hangman game service,
 * so this implementation calls it through the declarative {@link HangmanGameServiceClient} and
 * applies the lobby slot rules locally.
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

    boolean slotUsernameAbsent = slotUsername == null;
    boolean slotBlank = !slotUsernameAbsent && slotUsername.isBlank();
    return slotUsernameAbsent || slotBlank;
  }
}
