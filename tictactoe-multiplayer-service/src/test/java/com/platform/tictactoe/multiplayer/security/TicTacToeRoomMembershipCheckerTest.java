package com.platform.tictactoe.multiplayer.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import com.platform.tictactoe.multiplayer.dto.User;
import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Tests for {@link TicTacToeRoomMembershipChecker}: only the two slot occupants are members.
 */
@ExtendWith(MockitoExtension.class)
class TicTacToeRoomMembershipCheckerTest {

  @Mock private TicTacToeGameServiceClient gameServiceClient;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private TicTacToeRoomMembershipChecker checker;

  @Test
  void slotOccupantIsMember() {
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setFirstUser("user-1");
    room.setSecondUser("user-2");
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    when(gameServiceClient.findRoom("room-1")).thenReturn(room);

    assertTrue(checker.isMember("alice", "room-1"));
  }

  @Test
  void nonOccupantIsNotMember() {
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setFirstUser("user-1");
    room.setSecondUser("user-2");
    when(userServiceClient.findByUsername("mallory")).thenReturn(new User("user-9", "mallory"));
    when(gameServiceClient.findRoom("room-1")).thenReturn(room);

    assertFalse(checker.isMember("mallory", "room-1"));
  }

  @Test
  void unknownRoomDeniesMembership() {
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    when(gameServiceClient.findRoom("missing")).thenReturn(null);

    assertFalse(checker.isMember("alice", "missing"));
  }
}
