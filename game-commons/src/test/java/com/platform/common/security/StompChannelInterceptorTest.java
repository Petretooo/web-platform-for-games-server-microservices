package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.MessageBuilder;

/**
 * Tests for {@link StompChannelInterceptor}: CONNECT authenticates the Bearer token in the frame
 * header (SEC-09) and binds the principal, SUBSCRIBE/SEND are restricted to broker and {@code /app}
 * destinations, and room membership is enforced when a checker is present.
 */
class StompChannelInterceptorTest {

  private static final String[] BROKERS = {"/tictactoe", "/hangman", "/chatroom"};

  private final MessageChannel channel = mock(MessageChannel.class);

  private final JwtTokenValidator tokenValidator = mock(JwtTokenValidator.class);

  @Test
  void connectWithoutTokenIsRejected() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertThrows(
        MessagingException.class, () -> interceptor.preSend(connectMessage(null), channel));
  }

  @Test
  void connectWithInvalidTokenIsRejected() {
    when(tokenValidator.validate("bad-token")).thenReturn(Optional.empty());
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertThrows(
        MessagingException.class, () -> interceptor.preSend(connectMessage("bad-token"), channel));
  }

  @Test
  void connectWithValidTokenBindsThePrincipal() {
    when(tokenValidator.validate("good-token")).thenReturn(Optional.of("alice"));
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    Message<?> message = connectMessage("good-token");
    Message<?> authenticated = assertDoesNotThrow(() -> interceptor.preSend(message, channel));

    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.wrap(authenticated);
    assertEquals(
        "alice",
        accessor.getSessionAttributes().get(StompChannelInterceptor.SESSION_ATTRIBUTE_USERNAME));
  }

  @Test
  void subscribeToBrokerDestinationPassesWithoutChecker() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertDoesNotThrow(
        () -> interceptor.preSend(subscribeMessage("/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void subscribeOutsideBrokerDestinationsIsRejected() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertThrows(
        MessagingException.class,
        () -> interceptor.preSend(subscribeMessage("/queue/private", "alice"), channel));
  }

  @Test
  void sendToBrokerTopicDirectlyIsRejected() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertThrows(
        MessagingException.class,
        () -> interceptor.preSend(sendMessage("/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void sendUnderAppPrefixPassesWithoutChecker() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertDoesNotThrow(
        () -> interceptor.preSend(sendMessage("/app/message/tictactoe/room-1", "alice"), channel));
  }

  @Test
  void nonMemberCannotSubscribeOrSend() {
    RoomMembershipChecker checker = mock(RoomMembershipChecker.class);
    when(checker.isMember("alice", "room-1")).thenReturn(false);
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, checker, tokenValidator);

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
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, checker, tokenValidator);

    assertDoesNotThrow(
        () -> interceptor.preSend(subscribeMessage("/tictactoe/room-1", "alice"), channel));
    assertDoesNotThrow(
        () -> interceptor.preSend(sendMessage("/app/message/tictactoe/room-1", "alice"), channel));
  }

  private Message<?> connectMessage(String token) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.CONNECT);
    if (token != null) {
      accessor.setNativeHeader("Authorization", "Bearer " + token);
    }
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  private Message<?> subscribeMessage(String destination, String username) {
    SimpMessageHeaderAccessor accessor =
        SimpMessageHeaderAccessor.create(SimpMessageType.SUBSCRIBE);
    accessor.setSessionAttributes(
        Map.of(StompChannelInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    accessor.setNativeHeader("destination", destination);
    return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
  }

  private Message<?> sendMessage(String destination, String username) {
    return sendMessage(destination, username, new byte[0]);
  }

  private Message<?> sendMessage(String destination, String username, byte[] payload) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
    accessor.setSessionAttributes(
        Map.of(StompChannelInterceptor.SESSION_ATTRIBUTE_USERNAME, username));
    accessor.setNativeHeader("destination", destination);
    return MessageBuilder.createMessage(payload, accessor.getMessageHeaders());
  }

  @Test
  void oversizedSendPayloadIsRejected() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    MessagingException exception =
        assertThrows(
            MessagingException.class,
            () ->
                interceptor.preSend(
                    sendMessage(
                        "/app/message/tictactoe/room-1",
                        "alice",
                        new byte[StompChannelInterceptor.MAX_SEND_PAYLOAD_BYTES + 1]),
                    channel));

    assertEquals(
        "STOMP SEND payload exceeds the maximum of "
            + StompChannelInterceptor.MAX_SEND_PAYLOAD_BYTES
            + " bytes",
        exception.getMessage());
  }

  @Test
  void sendPayloadAtTheLimitPasses() {
    StompChannelInterceptor interceptor =
        new StompChannelInterceptor(BROKERS, null, tokenValidator);

    assertDoesNotThrow(() ->
        interceptor.preSend(
            sendMessage(
                "/app/message/tictactoe/room-1",
                "alice",
                new byte[StompChannelInterceptor.MAX_SEND_PAYLOAD_BYTES]),
            channel));
  }
}
