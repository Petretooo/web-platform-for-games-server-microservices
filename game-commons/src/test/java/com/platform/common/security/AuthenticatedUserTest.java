package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tests for {@link AuthenticatedUser}: the verified principal is the only actor identity, and
 * unauthenticated or mismatched requests fail with 401/403 before any handler logic runs.
 */
class AuthenticatedUserTest {

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void currentUsernameIsEmptyWhenUnauthenticated() {
    assertEquals(Optional.empty(), AuthenticatedUser.currentUsername());
  }

  @Test
  void requireUsernameThrows401WhenUnauthenticated() {
    ResponseStatusException exception =
        assertThrows(ResponseStatusException.class, () -> AuthenticatedUser.requireUsername());

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  @Test
  void requireUsernameEqualsThrows401WhenUnauthenticated() {
    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class, () -> AuthenticatedUser.requireUsernameEquals("alice"));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  @Test
  void requireUsernameEqualsThrows403ForAnotherUser() {
    authenticateAs("alice");

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class, () -> AuthenticatedUser.requireUsernameEquals("bob"));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
  }

  @Test
  void requireUsernameEqualsAcceptsThePrincipalCaseInsensitively() {
    authenticateAs("Alice");

    assertDoesNotThrow(() -> AuthenticatedUser.requireUsernameEquals("alice"));
  }

  private void authenticateAs(String username) {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
  }
}
