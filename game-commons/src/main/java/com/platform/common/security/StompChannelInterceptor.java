package com.platform.common.security;

import com.platform.common.stomp.StompProtocol;
import java.util.Arrays;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;

/**
 * Inbound STOMP authorization (SEC-03, SEC-09). CONNECT authenticates the platform JWT carried
 * in the frame's {@code Authorization: Bearer} header - never in the URL - and binds the verified
 * username to the session; SUBSCRIBE is restricted to the service's broker destinations and SEND
 * to the {@code /app} prefix, so clients cannot publish directly to server-owned broadcast
 * topics. When a {@link RoomMembershipChecker} is present, room-scoped destinations additionally
 * require the principal to be a member of the room named by the destination's last segment.
 */
public class StompChannelInterceptor implements ChannelInterceptor {

  /**
   * Session attribute under which the username verified at CONNECT is stored, so downstream
   * handlers and messaging can identify the connected user.
   */
  public static final String SESSION_ATTRIBUTE_USERNAME = "username";

  private static final Logger logger = LoggerFactory.getLogger(StompChannelInterceptor.class);

  private static final String APPLICATION_PREFIX = "/app";

  private static final String BEARER_PREFIX = "Bearer ";

  /**
   * Maximum STOMP SEND payload in bytes (SEC-13): game moves and chat messages are small; a
   * larger frame is abuse and is rejected before any handler sees it. Chat text is additionally
   * capped at 500 characters by the chat service (CHAT-05). The value is defined once in
   * {@link StompProtocol} (RT-01) so the contract fixtures and this guard cannot drift.
   */
  public static final int MAX_SEND_PAYLOAD_BYTES = StompProtocol.MAX_SEND_PAYLOAD_BYTES;

  private final String[] brokerDestinations;

  private final RoomMembershipChecker membershipChecker;

  private final JwtTokenValidator tokenValidator;

  public StompChannelInterceptor(
      String[] brokerDestinations,
      RoomMembershipChecker membershipChecker,
      JwtTokenValidator tokenValidator) {
    // Defensive copy: the caller may mutate the array after construction.
    this.brokerDestinations = brokerDestinations.clone();
    this.membershipChecker = membershipChecker;
    this.tokenValidator = tokenValidator;
  }

  @Override
  public Message<?> preSend(Message<?> message, MessageChannel channel) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.wrap(message);
    SimpMessageType type = accessor.getMessageType();
    if (type == null) {
      return message;
    }
    switch (type) {
      case CONNECT -> {
        return authenticateConnect(message, accessor);
      }
      case SUBSCRIBE -> authorizeSubscribe(accessor);
      case MESSAGE -> {
        rejectOversizedSend(message);
        authorizeSend(accessor);
      }
      default -> {
        // DISCONNECT and other frames carry no destination to authorize.
      }
    }
    return message;
  }

  private Message<?> authenticateConnect(Message<?> message, SimpMessageHeaderAccessor accessor) {
    String authorization = firstNativeHeader(accessor, "Authorization");
    String token =
        switch (authorization) {
          case null -> null;
          case String header when header.startsWith(BEARER_PREFIX) ->
              header.substring(BEARER_PREFIX.length());
          default -> null;
        };
    String username =
        token == null || token.isBlank() ? null : tokenValidator.validate(token).orElse(null);
    if (username == null) {
      throw new MessagingException("STOMP CONNECT without a valid Bearer token");
    }
    java.util.Map<String, Object> existingAttributes = accessor.getSessionAttributes();
    java.util.Map<String, Object> sessionAttributes =
        existingAttributes == null ? new java.util.HashMap<>() : existingAttributes;
    sessionAttributes.put(SESSION_ATTRIBUTE_USERNAME, username);
    accessor.setSessionAttributes(sessionAttributes);
    return org.springframework.messaging.support.MessageBuilder.createMessage(
        message.getPayload(), accessor.getMessageHeaders());
  }

  private void requirePrincipal(SimpMessageHeaderAccessor accessor) {
    if (principalUsername(accessor).isEmpty()) {
      throw new MessagingException("STOMP frame without a verified principal");
    }
  }

  private void authorizeSubscribe(SimpMessageHeaderAccessor accessor) {
    String destination = firstNativeHeader(accessor, "destination");
    if (destination == null || destination.isBlank()) {
      throw new MessagingException("SUBSCRIBE without a destination");
    }
    if (destination.startsWith("/user/")) {
      // User destinations are scoped to the principal by the broker itself.
      requirePrincipal(accessor);
      return;
    }
    if (!Arrays.stream(brokerDestinations).anyMatch(destination::startsWith)) {
      throw new MessagingException("SUBSCRIBE to a non-broker destination: " + destination);
    }
    // QA-07: a verified principal is required even when no membership
    // checker is configured, so a frame that never went through CONNECT
    // cannot subscribe.
    requirePrincipal(accessor);
    requireMembership(accessor, destination);
  }

  private void rejectOversizedSend(Message<?> message) {
    Object payload = message.getPayload();
    int size =
        switch (payload) {
          case byte[] bytes -> bytes.length;
          case String text -> text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
          case null -> 0;
          default -> -1;
        };
    if (size > MAX_SEND_PAYLOAD_BYTES) {
      logger.warn("Rejected oversized STOMP SEND payload: {} bytes", size);
      throw new MessagingException(
          "STOMP SEND payload exceeds the maximum of " + MAX_SEND_PAYLOAD_BYTES + " bytes");
    }
  }

  private void authorizeSend(SimpMessageHeaderAccessor accessor) {
    String destination = firstNativeHeader(accessor, "destination");
    if (destination == null || !destination.startsWith(APPLICATION_PREFIX + "/")) {
      throw new MessagingException("SEND must target the /app prefix, not a broker topic");
    }
    // QA-07: same principal requirement as SUBSCRIBE, checker or not.
    requirePrincipal(accessor);
    requireMembership(accessor, destination);
  }

  private void requireMembership(SimpMessageHeaderAccessor accessor, String destination) {
    if (membershipChecker == null) {
      return;
    }
    String username =
        principalUsername(accessor)
            .orElseThrow(() -> new MessagingException("STOMP frame without a verified principal"));
    String roomId = lastSegment(destination);
    if (roomId == null || !membershipChecker.isMember(username, roomId)) {
      logger.warn("Rejected STOMP frame for non-member {} on {}", username, destination);
      throw new MessagingException("Principal is not a member of the room");
    }
  }

  private static String firstNativeHeader(SimpMessageHeaderAccessor accessor, String name) {
    java.util.List<String> values = accessor.getNativeHeader(name);
    return values == null || values.isEmpty() ? null : values.getFirst();
  }

  private static String lastSegment(String destination) {
    String trimmed =
        destination.endsWith("/")
            ? destination.substring(0, destination.length() - 1)
            : destination;
    int slash = trimmed.lastIndexOf('/');
    return slash >= 0 && slash < trimmed.length() - 1 ? trimmed.substring(slash + 1) : null;
  }

  private static java.util.Optional<String> principalUsername(SimpMessageHeaderAccessor accessor) {
    Map<String, Object> sessionAttributes = accessor.getSessionAttributes();
    if (sessionAttributes == null) {
      return java.util.Optional.empty();
    }
    Object username = sessionAttributes.get(SESSION_ATTRIBUTE_USERNAME);
    return username instanceof String value && !value.isBlank()
        ? java.util.Optional.of(value)
        : java.util.Optional.empty();
  }
}
