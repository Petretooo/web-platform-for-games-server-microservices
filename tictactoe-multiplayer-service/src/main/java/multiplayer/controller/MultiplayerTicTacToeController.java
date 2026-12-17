package multiplayer.controller;

import multiplayer.dto.LobbyDto;
import multiplayer.dto.TicTacToeDto;
import multiplayer.dto.TicTacToeResultDto;
import multiplayer.service.MultiplayerTicTacToeService;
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

  /**
   * Constructs the controller over the multiplayer service.
   *
   * @param multiplayerTicTacToeService the service processing tries and lobby messages
   */
  public MultiplayerTicTacToeController(MultiplayerTicTacToeService multiplayerTicTacToeService) {
    this.multiplayerTicTacToeService = multiplayerTicTacToeService;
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
  public TicTacToeResultDto receiveTry(
      @DestinationVariable String gameRoomId, @Payload TicTacToeDto message) {

    TicTacToeResultDto resultsDto = multiplayerTicTacToeService.processGameTry(gameRoomId, message);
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
  public LobbyDto lobby(@DestinationVariable String gameRoomId, @Payload LobbyDto message) {

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);
    return assignedMessage;
  }
}
