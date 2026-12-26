package com.platform.hangman.multiplayer.security;

import com.platform.common.security.RoomMembershipChecker;
import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import com.platform.hangman.multiplayer.client.UserServiceClient;
import com.platform.hangman.multiplayer.dto.GameRoomInfoDto;
import com.platform.hangman.multiplayer.dto.RoomUserDto;
import com.platform.hangman.multiplayer.dto.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Room membership for hangman: the principal's user id must occupy one of the room's two
 * player slots, resolved through the game service and the user service.
 */
@Component
public class HangmanRoomMembershipChecker implements RoomMembershipChecker {

  private static final Logger logger = LoggerFactory.getLogger(HangmanRoomMembershipChecker.class);

  private final HangmanGameServiceClient gameServiceClient;

  private final UserServiceClient userServiceClient;

  public HangmanRoomMembershipChecker(
      HangmanGameServiceClient gameServiceClient, UserServiceClient userServiceClient) {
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
      GameRoomInfoDto room = gameServiceClient.findRoom(roomId);
      if (room == null) {
        return false;
      }
      return occupiesSlot(room.getFirstUser(), user.getUserId())
          || occupiesSlot(room.getSecondUser(), user.getUserId());
    } catch (RestClientException exception) {
      if (logger.isDebugEnabled()) {
        logger.debug(
            "Membership lookup failed for {} in {}: {}", username, roomId, exception.getMessage());
      }
      return false;
    }
  }

  private static boolean occupiesSlot(RoomUserDto slot, String userId) {
    return slot != null && userId.equals(slot.getUserId());
  }
}
