package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.MessageBuilder;

/**
 * Tests for {@link StompChannelInterceptor}: CONNECT requires a principal, SUBSCRIBE/SEND are
 * restricted to broker and {@code /app} destinations, and room membership is enforced when a
 * checker is present.
 */
class StompChannelInterceptorTest {

  private static final String[] BROKERS = {"/tictactoe", "/hangman", "/chatroom"};

  private final MessageChannel channel = mock(MessageChannel.class);

  @Test
  void connectWithoutPrincipalIsRejected() {
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, null);

    assertThrows(
        MessagingException.class, () -> interceptor.preSend(connectMessage(null), channel));
  }

  @Test
  void connectWithPrincipalPasses() {
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, null);

    assertDoesNotThrow(() -> interceptor.preSend(connectMessage("alice"), channel));
  }

  @Test
  void subscribeToBrokerDestinationPassesWithoutChecker() {
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, null);

    assertDoesNotThrow(
        () -> interceptor.preSend(subscribeMessage("/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void subscribeOutsideBrokerDestinationsIsRejected() {
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, null);

    assertThrows(
        MessagingException.class,
        () -> interceptor.preSend(subscribeMessage("/queue/private", "alice"), channel));
  }

  @Test
  void sendToBrokerTopicDirectlyIsRejected() {
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, null);

    assertThrows(
        MessagingException.class,
        () -> interceptor.preSend(sendMessage("/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void sendUnderAppPrefixPassesWithoutChecker() {
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, null);

    assertDoesNotThrow(
        () -> interceptor.preSend(sendMessage("/app/message/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void nonMemberCannotSubscribeOrSend() {
    RoomMembershipChecker checker = mock(RoomMembershipChecker.class);
    when(checker.isMember("alice", "room-1")).thenReturn(false);
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, checker);

    assertThrows(
        MessagingException.class,
        () -> interceptor.preSend(subscribeMessage("/tictactoe/room-1", "alice"), channel));
    assertThrows(
        MessagingException.class,
        () -> interceptor.preSend(sendMessage("/app/message/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void memberCanSubscribeAndSend() {
    RoomMembershipChecker checker = mock(RoomMembershipChecker.class);
    when(checker.isMember("alice", "room-1")).thenReturn(true);
    StompChannelInterceptor interceptor = new StompChannelInterceptor(BROKERS, checker);

    assertDoesNotThrow(
        () -> interceptor.preSend(subscribeMessage("/tictactoe/room-1", "alice"), channel));
    assertDoesNotThrow(
        () -> interceptor.preSend(sendMessage("/app/message/tictactoe/room-1", "alice"), channel));
  }

  private Message<?> connectMessage(String username) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.CONNECT);
    if (username != null) {
      accessor.setSessionAttributes(
          Map.of(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    }
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  private Message<?> subscribeMessage(String destination, String username) {
    SimpMessageHeaderAccessor accessor =
        SimpMessageHeaderAccessor.create(SimpMessageType.SUBSCRIBE);
    accessor.setNativeHeader("destination", destination);
    accessor.setSessionAttributes(
        Map.of(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  private Message<?> sendMessage(String destination, String username) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
    accessor.setNativeHeader("destination", destination);
    accessor.setSessionAttributes(
        Map.of(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }
}
