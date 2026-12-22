package com.platform.chat.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.platform.chat.client.DotsAndBoxesGameServiceClient;
import com.platform.chat.client.HangmanGameServiceClient;
import com.platform.chat.client.TicTacToeGameServiceClient;
import com.platform.chat.client.UserServiceClient;
import com.platform.chat.dto.GameRoomInfoDto;
import com.platform.chat.dto.RoomUserDto;
import com.platform.chat.dto.User;
import com.platform.chat.model.GameRoom;
import com.platform.chat.model.TicTacToeGameRoom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Tests for {@link GameRoomMembershipChecker}: membership is proven against any of the three
 * game services; non-members and unknown rooms are denied.
 */
@ExtendWith(MockitoExtension.class)
class GameRoomMembershipCheckerTest {

  @Mock private UserServiceClient userServiceClient;

  @Mock private TicTacToeGameServiceClient ticTacToeGameServiceClient;

  @Mock private HangmanGameServiceClient hangmanGameServiceClient;

  @Mock private DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient;

  @InjectMocks private GameRoomMembershipChecker checker;

  @Test
  void ticTacToeSlotOccupantIsMember() {
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    TicTacToeGameRoom room = new TicTacToeGameRoom("room-1", "user-1", "user-2");
    when(ticTacToeGameServiceClient.findRoom("room-1")).thenReturn(room);

    assertTrue(checker.isMember("alice", "room-1"));
  }

  @Test
  void hangmanSlotOccupantIsMember() {
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    GameRoomInfoDto room =
        new GameRoomInfoDto("room-1", new RoomUserDto("user-1"), new RoomUserDto("user-2"));
    when(hangmanGameServiceClient.findRoom("room-1")).thenReturn(room);

    assertTrue(checker.isMember("alice", "room-1"));
  }

  @Test
  void dotsAndBoxesSlotOccupantIsMember() {
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    GameRoom room = new GameRoom("room-1", "user-1", "user-2");
    when(dotsAndBoxesGameServiceClient.findRoom("room-1")).thenReturn(room);

    assertTrue(checker.isMember("alice", "room-1"));
  }

  @Test
  void nonMemberIsDenied() {
    when(userServiceClient.findByUsername("mallory")).thenReturn(new User("user-9", "mallory"));
    when(ticTacToeGameServiceClient.findRoom("room-1"))
        .thenReturn(new TicTacToeGameRoom("room-1", "user-1", "user-2"));
    when(hangmanGameServiceClient.findRoom("room-1")).thenReturn(null);
    when(dotsAndBoxesGameServiceClient.findRoom("room-1")).thenReturn(null);

    assertFalse(checker.isMember("mallory", "room-1"));
  }

  @Test
  void unknownUserIsDenied() {
    when(userServiceClient.findByUsername("ghost")).thenReturn(null);

    assertFalse(checker.isMember("ghost", "room-1"));
  }
}
