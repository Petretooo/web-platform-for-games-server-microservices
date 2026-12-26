package com.platform.tictactoe.multiplayer.security;

import com.platform.common.security.RoomMembershipChecker;
import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import com.platform.tictactoe.multiplayer.dto.User;
import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Room membership for tic-tac-toe: the principal's user id must occupy one of the room's two
 * slots, resolved through the game service and the user service.
 */
@Component
public class TicTacToeRoomMembershipChecker implements RoomMembershipChecker {

  private static final Logger logger =
      LoggerFactory.getLogger(TicTacToeRoomMembershipChecker.class);

  private final TicTacToeGameServiceClient gameServiceClient;

  private final UserServiceClient userServiceClient;

  public TicTacToeRoomMembershipChecker(
      TicTacToeGameServiceClient gameServiceClient, UserServiceClient userServiceClient) {
    this.gameServiceClient = gameServiceClient;
    this.userServiceClient = userServiceClient;
  }

  @Override
  public boolean isMember(String username, String roomId) {
    try {
      User user = userServiceClient.findByUsername(username);
      if (user == null || user.getUserId() == null) {
        return false;
      }
      TicTacToeGameRoom room = gameServiceClient.findRoom(roomId);
      return room != null
          && (user.getUserId().equals(room.getFirstUser())
              || user.getUserId().equals(room.getSecondUser()));
    } catch (RestClientException exception) {
      if (logger.isDebugEnabled()) {
        logger.debug(
            "Membership lookup failed for {} in {}: {}", username, roomId, exception.getMessage());
      }
      return false;
    }
  }
}
