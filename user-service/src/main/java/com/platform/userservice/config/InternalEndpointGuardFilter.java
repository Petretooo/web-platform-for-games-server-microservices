package com.platform.userservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Guards the internal credential endpoints ({@code /api/v1/internal/users/**}) and account
 * creation ({@code POST /api/v1/users}) at the user-service itself, so direct backend access
 * bypassing the api-gateway cannot retrieve password hashes or create accounts with
 * client-chosen credentials (SEC-06). Callers must present the shared internal-service secret in
 * the {@value #HEADER} header; missing or wrong credentials are rejected with 403. Other methods
 * on the collection (public lookups) pass through.
 */
public class InternalEndpointGuardFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(InternalEndpointGuardFilter.class);

  /**
   * Header carrying the shared internal-service secret.
   */
  public static final String HEADER = "X-Internal-Service";

  private final String expectedSecret;

  public InternalEndpointGuardFilter(String expectedSecret) {
    this.expectedSecret = expectedSecret;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    if (!isGuarded(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    String presented = request.getHeader(HEADER);
    if (presented == null || !Objects.equals(presented, expectedSecret)) {
      logger.warn("Rejected internal credential request without a valid service credential");
      response.setStatus(HttpStatus.FORBIDDEN.value());
      return;
    }
    filterChain.doFilter(request, response);
  }

  private static boolean isGuarded(HttpServletRequest request) {
    String uri = request.getRequestURI();
    if (uri == null) {
      // No URI available (unit-test doubles): preserve the previous fail-closed behaviour.
      return true;
    }
    if (uri.startsWith("/api/v1/internal/users/") || "/api/v1/internal/users".equals(uri)) {
      return true;
    }
    return "/api/v1/users".equals(uri) && "POST".equalsIgnoreCase(request.getMethod());
  }
}
