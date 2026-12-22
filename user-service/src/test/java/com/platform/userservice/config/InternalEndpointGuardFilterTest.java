package com.platform.userservice.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

/**
 * Tests for {@link InternalEndpointGuardFilter}: only the shared service credential passes.
 */
@ExtendWith(MockitoExtension.class)
class InternalEndpointGuardFilterTest {

  private static final String SECRET = "test-secret";

  @Mock private HttpServletRequest request;

  @Mock private HttpServletResponse response;

  @Mock private FilterChain filterChain;

  private InternalEndpointGuardFilter filter;

  @BeforeEach
  void setUp() {
    filter = new InternalEndpointGuardFilter(SECRET);
  }

  @Test
  void validCredentialPassesThrough() throws Exception {
    when(request.getHeader(InternalEndpointGuardFilter.HEADER)).thenReturn(SECRET);

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }

  @Test
  void missingCredentialIsForbidden() throws Exception {
    when(request.getHeader(InternalEndpointGuardFilter.HEADER)).thenReturn(null);

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.FORBIDDEN.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void wrongCredentialIsForbidden() throws Exception {
    when(request.getHeader(InternalEndpointGuardFilter.HEADER)).thenReturn("wrong");

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.FORBIDDEN.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void postToUserCollectionWithoutCredentialIsForbidden() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/v1/users");
    when(request.getMethod()).thenReturn("POST");
    when(request.getHeader(InternalEndpointGuardFilter.HEADER)).thenReturn(null);

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.FORBIDDEN.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void getUserLookupPassesThroughWithoutCredential() throws Exception {
    when(request.getRequestURI()).thenReturn("/api/v1/users/someone");

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }
}
