package multiplayer.controller;

import multiplayer.dto.DotsAndBoxesDto;
import multiplayer.dto.DotsAndBoxesResultDto;
import multiplayer.dto.LobbyDto;
import multiplayer.service.MultiplayerDotsAndBoxesService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

/**
 * The STOMP surface of the dots-and-boxes multiplayer service: game tries and lobby messages
 * arrive on the {@code /message} destinations and are broadcast back on the room's topic. The
 * handlers stay thin — the multiplayer service performs the room lookups, game checks and slot
 * assignments.
 */
@Controller
public class MultiplayerDotsAndBoxesController {

  /**
   * The service processing game tries and assigning lobby slots.
   */
  private final MultiplayerDotsAndBoxesService multiplayerDotsAndBoxesService;

  /**
   * Constructs the controller over the multiplayer service.
   *
   * @param multiplayerDotsAndBoxesService the service processing tries and lobby messages
   */
  public MultiplayerDotsAndBoxesController(
      MultiplayerDotsAndBoxesService multiplayerDotsAndBoxesService) {
    this.multiplayerDotsAndBoxesService = multiplayerDotsAndBoxesService;
  }

  /**
   * Processes one game try received from a room client and returns the result to broadcast.
   *
   * @param gameRoomId the id of the room the try was sent to
   * @param message the try received from a client
   * @return the result broadcast back to the room
   */
  @MessageMapping("/message/dotsandboxes/{gameRoomId}")
  @SendTo("/dotsandboxes/{gameRoomId}")
  public DotsAndBoxesResultDto receiveTry(
      @DestinationVariable String gameRoomId, @Payload DotsAndBoxesDto message) {

    DotsAndBoxesResultDto resultsDto =
        multiplayerDotsAndBoxesService.processGameTry(gameRoomId, message);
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
  @MessageMapping("/message/dotsandboxes/lobby/{gameRoomId}")
  @SendTo("/dotsandboxes/public/lobby/{gameRoomId}")
  public LobbyDto lobby(@DestinationVariable String gameRoomId, @Payload LobbyDto message) {

    LobbyDto assignedMessage = multiplayerDotsAndBoxesService.assignLobbySlot(message);
    return assignedMessage;
  }
}
