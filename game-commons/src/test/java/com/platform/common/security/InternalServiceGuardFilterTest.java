package com.platform.common.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

/**
 * Tests for {@link InternalServiceGuardFilter}: guarded paths require the service credential,
 * unguarded paths pass through untouched.
 */
@ExtendWith(MockitoExtension.class)
class InternalServiceGuardFilterTest {

  private static final String SECRET = "test-secret";

  @Mock private HttpServletRequest request;

  @Mock private HttpServletResponse response;

  @Mock private FilterChain filterChain;

  private final InternalServiceGuardFilter filter =
      new InternalServiceGuardFilter(SECRET, List.of("/api/v1/tictactoe/rooms/*/validations"));

  @Test
  void guardedPathWithValidCredentialPasses() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/v1/tictactoe/rooms/room-1/validations");
    when(request.getHeader(InternalServiceGuardFilter.HEADER)).thenReturn(SECRET);

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }

  @Test
  void guardedPathWithoutCredentialIsForbidden() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/v1/tictactoe/rooms/room-1/validations");
    when(request.getHeader(InternalServiceGuardFilter.HEADER)).thenReturn(null);

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.FORBIDDEN.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void guardedPathWithWrongCredentialIsForbidden() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/v1/tictactoe/rooms/room-1/validations");
    when(request.getHeader(InternalServiceGuardFilter.HEADER)).thenReturn("not-the-secret");

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.FORBIDDEN.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void unguardedPathPassesWithoutCredential() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/v1/tictactoe/rooms/room-1");

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }
}
