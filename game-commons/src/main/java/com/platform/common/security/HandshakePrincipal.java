package com.platform.common.security;

import java.util.Map;
import java.util.Optional;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;

/**
 * Resolves the verified username bound to a STOMP session by {@link JwtHandshakeInterceptor}.
 * Controllers must derive the sender from this principal instead of trusting sender fields in
 * client-supplied message payloads.
 */
public final class HandshakePrincipal {

  private HandshakePrincipal() {}

  /**
   * The username stored in the handshake session attributes, or empty when the connection has no
   * verified principal.
   */
  public static Optional<String> username(MessageHeaders headers) {
    if (headers == null) {
      return Optional.empty();
    }
    Map<String, Object> sessionAttributes = SimpMessageHeaderAccessor.getSessionAttributes(headers);
    if (sessionAttributes == null) {
      return Optional.empty();
    }
    Object username = sessionAttributes.get(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME);
    return username instanceof String value && !value.isBlank()
        ? Optional.of(value)
        : Optional.empty();
  }
}
