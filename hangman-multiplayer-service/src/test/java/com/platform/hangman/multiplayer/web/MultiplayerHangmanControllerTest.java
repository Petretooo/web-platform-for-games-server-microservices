package com.platform.hangman.multiplayer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.common.security.StompChannelInterceptor;
import com.platform.hangman.multiplayer.client.UserServiceClient;
import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import com.platform.hangman.multiplayer.dto.GameRoomTryDto;
import com.platform.hangman.multiplayer.dto.LobbyDto;
import com.platform.hangman.multiplayer.dto.User;
import com.platform.hangman.multiplayer.service.MultiplayerHangmanService;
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
 * Unit tests for {@link MultiplayerHangmanController}: both STOMP handlers delegate to the
 * multiplayer service and hand its result straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerHangmanControllerTest {

  private static final String ROOM_ID = "room-1";

  @Mock private MultiplayerHangmanService multiplayerHangmanService;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private MultiplayerHangmanController controller;

  @Test
  void testReceiveHangmanTryDelegatesToTheServiceAndReturnsTheResult() {

    GameRoomTryDto message = new GameRoomTryDto();
    message.setUserId("spoofed-id");
    message.setSenderName("spoofed");
    GameRoomResultsDto serviceResult = new GameRoomResultsDto();
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    when(multiplayerHangmanService.processTry(ROOM_ID, message)).thenReturn(serviceResult);

    GameRoomResultsDto resultsDto =
        controller.receiveHangmanTry(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerHangmanService).processTry(ROOM_ID, message);
    assertThat(resultsDto).isSameAs(serviceResult);
    assertThat(message.getUserId()).isEqualTo("user-1");
    assertThat(message.getSenderName()).isEqualTo("alice");
  }

  @Test
  void testReceiveHangmanTryRejectsMessageWithoutPrincipal() {

    GameRoomTryDto message = new GameRoomTryDto();

    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            controller.receiveHangmanTry(
                ROOM_ID, message, SimpMessageHeaderAccessor.create().getMessageHeaders()))
        .isInstanceOf(MessagingException.class);
  }

  @Test
  void testLobbyDelegatesToTheServiceAndReturnsTheAssignedMessage() {

    LobbyDto message = new LobbyDto();
    message.setSenderUsername("spoofed");
    LobbyDto assignedMessage = new LobbyDto();
    when(multiplayerHangmanService.assignLobbySlot(ROOM_ID, message)).thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerHangmanService).assignLobbySlot(ROOM_ID, message);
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
