package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;

/**
 * Tests for {@link HandshakePrincipal}: the username is read from the handshake session
 * attributes, and missing or blank values yield empty.
 */
class HandshakePrincipalTest {

  @Test
  void returnsUsernameFromSessionAttributes() {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create();
    accessor.setSessionAttributes(
        Map.of(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME, "alice"));

    assertEquals(Optional.of("alice"), HandshakePrincipal.username(accessor.getMessageHeaders()));
  }

  @Test
  void returnsEmptyWhenNoSessionAttributes() {
    assertTrue(
        HandshakePrincipal.username(SimpMessageHeaderAccessor.create().getMessageHeaders())
            .isEmpty());
  }

  @Test
  void returnsEmptyForNullHeaders() {
    assertTrue(HandshakePrincipal.username(null).isEmpty());
  }
}
