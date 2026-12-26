package com.platform.tictactoe.multiplayer.web;

import com.platform.common.security.HandshakePrincipal;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import com.platform.tictactoe.multiplayer.dto.LobbyDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;
import com.platform.tictactoe.multiplayer.dto.User;
import com.platform.tictactoe.multiplayer.service.MultiplayerTicTacToeService;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

/**
 * The STOMP surface of the tictactoe multiplayer service: game tries and lobby messages arrive on
 * the {@code /message} destinations and are broadcast back on the room's topic. The handlers stay
 * thin — the multiplayer service performs the room lookups, game checks and slot assignments.
 */
@Controller
public class MultiplayerTicTacToeController {

  /**
   * The service processing game tries and assigning lobby slots.
   */
  private final MultiplayerTicTacToeService multiplayerTicTacToeService;

  private final UserServiceClient userServiceClient;

  /**
   * Constructs the controller over the multiplayer service.
   *
   * @param multiplayerTicTacToeService the service processing tries and lobby messages
   */
  public MultiplayerTicTacToeController(
      MultiplayerTicTacToeService multiplayerTicTacToeService,
      UserServiceClient userServiceClient) {
    this.multiplayerTicTacToeService = multiplayerTicTacToeService;
    this.userServiceClient = userServiceClient;
  }

  /**
   * Processes one game try received from a room client and returns the result to broadcast.
   *
   * @param gameRoomId the id of the room the try was sent to
   * @param message the try received from a client
   * @return the result broadcast back to the room
   */
  @MessageMapping("/message/tictactoe/{gameRoomId}")
  @SendTo("/tictactoe/{gameRoomId}")
  // MessageHeaders is a concrete Spring messaging type with no interface
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.LooseCoupling")
  public TicTacToeResultDto receiveTry(
      @DestinationVariable String gameRoomId,
      @Payload TicTacToeDto message,
      MessageHeaders headers) {

    // SEC-02: sender id is derived from the verified handshake principal, never the payload.
    message.setSenderId(resolveUserId(requirePrincipalUsername(headers)));

    TicTacToeResultDto resultsDto = multiplayerTicTacToeService.processTry(gameRoomId, message);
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
  @MessageMapping("/message/tictactoe/lobby/{gameRoomId}")
  @SendTo("/tictactoe/public/lobby/{gameRoomId}")
  // MessageHeaders is a concrete Spring messaging type with no interface
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.LooseCoupling")
  public LobbyDto lobby(
      @DestinationVariable String gameRoomId, @Payload LobbyDto message, MessageHeaders headers) {

    // SEC-02: sender username is derived from the verified handshake principal.
    message.setSenderUsername(requirePrincipalUsername(headers));

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(gameRoomId, message);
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
