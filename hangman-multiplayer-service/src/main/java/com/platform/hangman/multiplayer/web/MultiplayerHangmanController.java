package com.platform.hangman.multiplayer.web;

import com.platform.common.security.HandshakePrincipal;
import com.platform.hangman.multiplayer.client.UserServiceClient;
import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import com.platform.hangman.multiplayer.dto.GameRoomTryDto;
import com.platform.hangman.multiplayer.dto.LobbyDto;
import com.platform.hangman.multiplayer.dto.User;
import com.platform.hangman.multiplayer.service.MultiplayerHangmanService;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

/**
 * The STOMP surface of the hangman multiplayer service: game tries and lobby messages arrive on
 * the {@code /message} destinations and are broadcast back on the room's topic. The handlers stay
 * thin — the multiplayer service performs the room lookups, game checks and slot assignments.
 */
@Controller
public class MultiplayerHangmanController {

  /**
   * The service processing game tries and assigning lobby slots.
   */
  private final MultiplayerHangmanService multiplayerHangmanService;

  private final UserServiceClient userServiceClient;

  /**
   * Constructs the controller over the multiplayer service.
   *
   * @param multiplayerHangmanService the service processing tries and lobby messages
   */
  public MultiplayerHangmanController(
      MultiplayerHangmanService multiplayerHangmanService, UserServiceClient userServiceClient) {
    this.multiplayerHangmanService = multiplayerHangmanService;
    this.userServiceClient = userServiceClient;
  }

  /**
   * Processes one game try received from a room client and returns the result to broadcast.
   *
   * @param gameRoomId the id of the room the try was sent to
   * @param message the try received from a client
   * @return the result broadcast back to the room
   */
  @MessageMapping("/message/hangman/{gameRoomId}")
  @SendTo("/hangman/{gameRoomId}")
  // MessageHeaders is a concrete Spring messaging type with no interface
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.LooseCoupling")
  public GameRoomResultsDto receiveHangmanTry(
      @DestinationVariable String gameRoomId,
      @Payload GameRoomTryDto message,
      MessageHeaders headers) {

    // SEC-02: sender identity is derived from the verified handshake principal.
    String principalUsername = requirePrincipalUsername(headers);
    message.setUserId(resolveUserId(principalUsername));
    message.setSenderName(principalUsername);

    GameRoomResultsDto resultsDto = multiplayerHangmanService.processTry(gameRoomId, message);
    return resultsDto;
  }

  /**
   * Assigns the sender of a lobby message to a lobby slot and returns it to broadcast. The room id
   * in the destination routes the broadcast; the lobby state travels inside the message.
   *
   * @param gameRoomId the id of the lobby the message was sent to
   * @param message the lobby message received from a client
   * @return the lobby message broadcast back to the lobby
   */
  @MessageMapping("/message/hangman/lobby/{gameRoomId}")
  @SendTo("/hangman/public/lobby/{gameRoomId}")
  // MessageHeaders is a concrete Spring messaging type with no interface
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.LooseCoupling")
  public LobbyDto lobby(
      @DestinationVariable String gameRoomId, @Payload LobbyDto message, MessageHeaders headers) {

    // SEC-02: sender username is derived from the verified handshake principal.
    message.setSenderUsername(requirePrincipalUsername(headers));

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(gameRoomId, message);
    return assignedMessage;
  }

  // MessageHeaders is a concrete Spring messaging type with no interface
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.LooseCoupling")
  private String requirePrincipalUsername(MessageHeaders headers) {
    return HandshakePrincipal.username(headers)
        .orElseThrow(() -> new MessagingException("STOMP message without a verified principal"));
  }

  private String resolveUserId(String username) {
    User user = userServiceClient.findByUsername(username);
    if (user == null || user.getUserId() == null) {
      throw new MessagingException("Unknown principal: " + username);
    }
    return user.getUserId();
  }
}
