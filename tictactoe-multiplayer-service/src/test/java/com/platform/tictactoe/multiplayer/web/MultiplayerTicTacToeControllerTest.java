package com.platform.tictactoe.multiplayer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.common.security.StompChannelInterceptor;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import com.platform.tictactoe.multiplayer.dto.LobbyDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;
import com.platform.tictactoe.multiplayer.dto.User;
import com.platform.tictactoe.multiplayer.service.MultiplayerTicTacToeService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;

/**
 * Unit tests for {@link MultiplayerTicTacToeController}: both STOMP handlers delegate to the
 * multiplayer service and hand its result straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerTicTacToeControllerTest {

  private static final String ROOM_ID = "room-1";

  @Mock private MultiplayerTicTacToeService multiplayerTicTacToeService;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private MultiplayerTicTacToeController controller;

  @Test
  void testReceiveTryDelegatesToTheServiceAndReturnsTheResult() {

    TicTacToeDto message = new TicTacToeDto();
    message.setSenderId("spoofed-id");
    TicTacToeResultDto serviceResult = new TicTacToeResultDto();
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    when(multiplayerTicTacToeService.processTry(ROOM_ID, message)).thenReturn(serviceResult);

    TicTacToeResultDto resultsDto = controller.receiveTry(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerTicTacToeService).processTry(ROOM_ID, message);
    assertThat(resultsDto).isSameAs(serviceResult);
    assertThat(message.getSenderId()).isEqualTo("user-1");
  }

  @Test
  void testReceiveTryRejectsMessageWithoutPrincipal() {

    TicTacToeDto message = new TicTacToeDto();

    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            controller.receiveTry(
                ROOM_ID, message, SimpMessageHeaderAccessor.create().getMessageHeaders()))
        .isInstanceOf(MessagingException.class);
  }

  @Test
  void testLobbyDelegatesToTheServiceAndReturnsTheAssignedMessage() {

    LobbyDto message = new LobbyDto();
    message.setSenderUsername("spoofed");
    LobbyDto assignedMessage = new LobbyDto();
    when(multiplayerTicTacToeService.assignLobbySlot(ROOM_ID, message)).thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerTicTacToeService).assignLobbySlot(ROOM_ID, message);
    assertThat(returnedMessage).isSameAs(assignedMessage);
    assertThat(message.getSenderUsername()).isEqualTo("alice");
  }

  private MessageHeaders headersFor(String username) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
    accessor.setSessionAttributes(
        Map.of(StompChannelInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    return accessor.getMessageHeaders();
  }
}
