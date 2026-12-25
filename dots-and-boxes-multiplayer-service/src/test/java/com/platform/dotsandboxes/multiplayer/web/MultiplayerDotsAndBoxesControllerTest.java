package com.platform.dotsandboxes.multiplayer.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.common.security.StompChannelInterceptor;
import com.platform.dotsandboxes.multiplayer.client.UserServiceClient;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.multiplayer.dto.LobbyDto;
import com.platform.dotsandboxes.multiplayer.dto.User;
import com.platform.dotsandboxes.multiplayer.service.MultiplayerDotsAndBoxesService;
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
 * Unit tests for {@link MultiplayerDotsAndBoxesController}: both STOMP handlers delegate to the
 * multiplayer service and hand its result straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerDotsAndBoxesControllerTest {

  private static final String ROOM_ID = "room-1";

  @Mock private MultiplayerDotsAndBoxesService multiplayerDotsAndBoxesService;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private MultiplayerDotsAndBoxesController controller;

  @Test
  void testReceiveTryDelegatesToTheServiceAndReturnsTheResult() {

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId("spoofed-id");
    DotsAndBoxesResultDto serviceResult = new DotsAndBoxesResultDto();
    when(userServiceClient.findByUsername("alice")).thenReturn(new User("user-1", "alice"));
    when(multiplayerDotsAndBoxesService.processTry(ROOM_ID, message)).thenReturn(serviceResult);

    DotsAndBoxesResultDto resultsDto = controller.receiveTry(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerDotsAndBoxesService).processTry(ROOM_ID, message);
    assertThat(resultsDto).isSameAs(serviceResult);
    assertThat(message.getSenderId()).isEqualTo("user-1");
  }

  @Test
  void testReceiveTryRejectsMessageWithoutPrincipal() {

    DotsAndBoxesDto message = new DotsAndBoxesDto();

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
    when(multiplayerDotsAndBoxesService.assignLobbySlot(ROOM_ID, message))
        .thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerDotsAndBoxesService).assignLobbySlot(ROOM_ID, message);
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
