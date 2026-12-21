package multiplayer.security;

import multiplayer.client.DotsAndBoxesGameServiceClient;
import multiplayer.client.UserServiceClient;
import multiplayer.dto.User;
import multiplayer.model.GameRoom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import platform.common.security.RoomMembershipChecker;

/**
 * Room membership for dots and boxes: the principal's user id must occupy one of the room's two
 * slots, resolved through the game service and the user service.
 */
@Component
public class DotsAndBoxesRoomMembershipChecker implements RoomMembershipChecker {

  private static final Logger logger =
      LoggerFactory.getLogger(DotsAndBoxesRoomMembershipChecker.class);

  private final DotsAndBoxesGameServiceClient gameServiceClient;

  private final UserServiceClient userServiceClient;

  public DotsAndBoxesRoomMembershipChecker(
      DotsAndBoxesGameServiceClient gameServiceClient, UserServiceClient userServiceClient) {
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
      GameRoom room = gameServiceClient.findRoom(roomId);
      return room != null
          && (user.getUserId().equals(room.getFirstUser())
              || user.getUserId().equals(room.getSecondUser()));
    } catch (RuntimeException exception) {
      logger.debug(
          "Membership lookup failed for {} in {}: {}", username, roomId, exception.getMessage());
      return false;
    }
  }
}
