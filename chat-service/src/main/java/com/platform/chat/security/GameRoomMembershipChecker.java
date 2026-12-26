package com.platform.chat.security;

import com.platform.chat.client.DotsAndBoxesGameServiceClient;
import com.platform.chat.client.HangmanGameServiceClient;
import com.platform.chat.client.TicTacToeGameServiceClient;
import com.platform.chat.client.UserServiceClient;
import com.platform.chat.dto.GameRoomInfoDto;
import com.platform.chat.dto.RoomUserDto;
import com.platform.chat.dto.User;
import com.platform.chat.model.GameRoom;
import com.platform.chat.model.TicTacToeGameRoom;
import com.platform.common.security.RoomMembershipChecker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * Chat room membership (CHAT-02): a chat room is a game room, so the principal's user id must
 * occupy one of the room's two slots in one of the three game services. Room ids are unique
 * across services, so each game client is tried in turn; lookup failures deny membership.
 */
@Component
public class GameRoomMembershipChecker implements RoomMembershipChecker {

  private static final Logger logger = LoggerFactory.getLogger(GameRoomMembershipChecker.class);

  private final UserServiceClient userServiceClient;

  private final TicTacToeGameServiceClient ticTacToeGameServiceClient;

  private final HangmanGameServiceClient hangmanGameServiceClient;

  private final DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient;

  public GameRoomMembershipChecker(
      UserServiceClient userServiceClient,
      TicTacToeGameServiceClient ticTacToeGameServiceClient,
      HangmanGameServiceClient hangmanGameServiceClient,
      DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient) {
    this.userServiceClient = userServiceClient;
    this.ticTacToeGameServiceClient = ticTacToeGameServiceClient;
    this.hangmanGameServiceClient = hangmanGameServiceClient;
    this.dotsAndBoxesGameServiceClient = dotsAndBoxesGameServiceClient;
  }

  @Override
  public boolean isMember(String username, String roomId) {
    String userId;
    try {
      User user = userServiceClient.findByUsername(username);
      if (user == null || user.getUserId() == null) {
        return false;
      }
      userId = user.getUserId();
    } catch (RestClientException exception) {
      if (logger.isDebugEnabled()) {
        logger.debug("User lookup failed for {}: {}", username, exception.getMessage());
      }
      return false;
    }
    return occupiesTicTacToeSlot(userId, roomId)
        || occupiesHangmanSlot(userId, roomId)
        || occupiesDotsAndBoxesSlot(userId, roomId);
  }

  private boolean occupiesTicTacToeSlot(String userId, String roomId) {
    try {
      TicTacToeGameRoom room = ticTacToeGameServiceClient.findRoom(roomId);
      return room != null
          && (userId.equals(room.getFirstUser()) || userId.equals(room.getSecondUser()));
    } catch (RestClientException exception) {
      return false;
    }
  }

  private boolean occupiesHangmanSlot(String userId, String roomId) {
    try {
      GameRoomInfoDto room = hangmanGameServiceClient.findRoom(roomId);
      return room != null
          && (occupiesSlot(room.getFirstUser(), userId)
              || occupiesSlot(room.getSecondUser(), userId));
    } catch (RestClientException exception) {
      return false;
    }
  }

  private boolean occupiesDotsAndBoxesSlot(String userId, String roomId) {
    try {
      GameRoom room = dotsAndBoxesGameServiceClient.findRoom(roomId);
      return room != null
          && (userId.equals(room.getFirstUser()) || userId.equals(room.getSecondUser()));
    } catch (RestClientException exception) {
      return false;
    }
  }

  private static boolean occupiesSlot(RoomUserDto slot, String userId) {
    return slot != null && userId.equals(slot.getUserId());
  }
}
