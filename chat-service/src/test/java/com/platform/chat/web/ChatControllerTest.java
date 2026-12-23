package com.platform.chat.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.service.ChatService;
import com.platform.chat.util.GameRoomStatus;
import com.platform.common.security.StompChannelInterceptor;
import java.util.List;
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
 * Unit tests for {@link ChatController}: the STOMP handler delegates the room's status event to
 * the chat service and hands its discussion straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class ChatControllerTest {

  private static final String ROOM_ID = "roomId";

  @Mock private ChatService chatService;

  @InjectMocks private ChatController chatController;

  @Test
  void testReceiveMessageDelegatesTheEventAndBroadcastsTheDiscussion() {

    Message incomingMessage = new Message();
    incomingMessage.setSenderName("spoofed");
    List<Message> noMessages = List.of();
    MessageDiscussion expectedDiscussion =
        new MessageDiscussion(GameRoomStatus.MESSAGE, noMessages);
    when(chatService.handleMessage(ROOM_ID, incomingMessage)).thenReturn(expectedDiscussion);

    MessageDiscussion discussion =
        chatController.receiveMessage(ROOM_ID, incomingMessage, headersFor("alice"));

    verify(chatService).handleMessage(ROOM_ID, incomingMessage);
    assertThat(discussion).isSameAs(expectedDiscussion);
    assertThat(incomingMessage.getSenderName()).isEqualTo("alice");
  }

  @Test
  void testReceiveMessageRejectsMessageWithoutPrincipal() {

    Message incomingMessage = new Message();

    org.assertj.core.api.Assertions.assertThatThrownBy(() ->
            chatController.receiveMessage(
                ROOM_ID, incomingMessage, SimpMessageHeaderAccessor.create().getMessageHeaders()))
        .isInstanceOf(MessagingException.class);
  }

  private MessageHeaders headersFor(String username) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
    accessor.setSessionAttributes(
        Map.of(StompChannelInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    return accessor.getMessageHeaders();
  }

  @Test
  void testReceiveMessageSurfacesValidationRejectionAsMessagingException() {

    Message incomingMessage = new Message();
    when(chatService.handleMessage(ROOM_ID, incomingMessage))
        .thenThrow(new com.platform.chat.service.ChatValidationException("blank"));

    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> chatController.receiveMessage(ROOM_ID, incomingMessage, headersFor("alice")))
        .isInstanceOf(MessagingException.class)
        .hasMessageContaining("blank");
  }

  @Test
  void testReceiveMessageBroadcastsNothingWhenTheServiceIgnoresTheEvent() {

    Message incomingMessage = new Message();
    when(chatService.handleMessage(ROOM_ID, incomingMessage)).thenReturn(null);

    MessageDiscussion discussion =
        chatController.receiveMessage(ROOM_ID, incomingMessage, headersFor("alice"));

    assertThat(discussion).isNull();
  }
}
