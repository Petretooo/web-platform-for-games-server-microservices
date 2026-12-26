package com.platform.chat.web;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.service.ChatService;
import com.platform.chat.service.ChatValidationException;
import com.platform.common.security.HandshakePrincipal;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

/**
 * STOMP entry point of the room chat: clients send chat room status events to the room's message
 * destination, and every subscriber of the room topic receives the discussion the chat service
 * produced. The handler stays thin — it parses the destination and payload, delegates the event,
 * and hands the discussion straight back for broadcasting.
 */
@Controller
public class ChatController {

  /**
   * STOMP destination clients send chat messages to, carrying the room id.
   */
  private static final String MESSAGE_DESTINATION = "/message/{roomId}";

  /**
   * STOMP destination every subscriber of a room receives the room's discussions on.
   */
  private static final String CHATROOM_DESTINATION = "/chatroom/{roomId}";

  /**
   * Chat service that turns status events into room discussions.
   */
  private final ChatService chatService;

  /**
   * Constructs the chat controller over the chat service.
   *
   * @param chatService the service that handles the chat room status events
   */
  public ChatController(ChatService chatService) {
    this.chatService = chatService;
  }

  /**
   * Handles one chat room status event for the room and returns the discussion to broadcast to
   * the room's subscribers; a null status produces no discussion and nothing is broadcast.
   *
   * @param roomId the id of the game room the event belongs to
   * @param message the chat message carrying the status event
   * @return the discussion to broadcast, or null when nothing should be broadcast
   */
  @MessageMapping(MESSAGE_DESTINATION)
  @SendTo(CHATROOM_DESTINATION)
  // MessageHeaders is a concrete Spring messaging type with no interface
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.LooseCoupling")
  public MessageDiscussion receiveMessage(
      @DestinationVariable String roomId, @Payload Message message, MessageHeaders headers) {

    // SEC-02: sender is derived from the verified handshake principal, never the payload.
    message.setSenderName(
        HandshakePrincipal.username(headers)
            .orElseThrow(
                () -> new MessagingException("STOMP message without a verified principal")));
    // CHAT-02: chat is room-broadcast; a client-supplied recipient is never trusted.
    message.setReceiverName(null);

    try {
      return chatService.handleMessage(roomId, message);
    } catch (ChatValidationException exception) {
      // CHAT-05: surface the rejection to the sender as a STOMP ERROR frame
      // instead of persisting or silently dropping the message.
      throw new MessagingException(exception.getMessage(), exception);
    }
  }
}
