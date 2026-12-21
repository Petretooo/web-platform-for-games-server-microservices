package multiplayer.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import multiplayer.client.UserServiceClient;
import multiplayer.dto.DotsAndBoxesDto;
import multiplayer.dto.DotsAndBoxesResultDto;
import multiplayer.dto.LobbyDto;
import multiplayer.dto.User;
import multiplayer.service.MultiplayerDotsAndBoxesService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import platform.common.security.JwtHandshakeInterceptor;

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
    when(multiplayerDotsAndBoxesService.processGameTry(ROOM_ID, message)).thenReturn(serviceResult);

    DotsAndBoxesResultDto resultsDto = controller.receiveTry(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerDotsAndBoxesService).processGameTry(ROOM_ID, message);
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
    when(multiplayerDotsAndBoxesService.assignLobbySlot(message)).thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message, headersFor("alice"));

    verify(multiplayerDotsAndBoxesService).assignLobbySlot(message);
    assertThat(returnedMessage).isSameAs(assignedMessage);
    assertThat(message.getSenderUsername()).isEqualTo("alice");
  }

  private MessageHeaders headersFor(String username) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
    accessor.setSessionAttributes(
        Map.of(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    return accessor.getMessageHeaders();
  }
}
