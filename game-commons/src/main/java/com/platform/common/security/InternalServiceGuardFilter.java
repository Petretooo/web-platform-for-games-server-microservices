package com.platform.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Guards internal-only endpoints (result checking, credential lookups) at the service itself, so
 * direct backend access bypassing the api-gateway cannot call them. Requests to the configured
 * path patterns must present the shared internal-service secret in the {@value #HEADER} header;
 * missing or wrong credentials are rejected with 403. Requests outside the patterns pass through.
 */
public class InternalServiceGuardFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(InternalServiceGuardFilter.class);

  /**
   * Header carrying the shared internal-service secret.
   */
  public static final String HEADER = "X-Internal-Service";

  private final String expectedSecret;

  private final List<String> guardedPatterns;

  private final AntPathMatcher pathMatcher = new AntPathMatcher();

  public InternalServiceGuardFilter(String expectedSecret, List<String> guardedPatterns) {
    this.expectedSecret = expectedSecret;
    // Defensive copy: the caller may mutate the list after construction.
    this.guardedPatterns = List.copyOf(guardedPatterns);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    boolean guarded =
        guardedPatterns.stream()
            .anyMatch(pattern -> pathMatcher.match(pattern, request.getRequestURI()));
    if (guarded) {
      String presented = request.getHeader(HEADER);
      if (presented == null || !Objects.equals(presented, expectedSecret)) {
        if (logger.isWarnEnabled()) {
          logger.warn(
              "Rejected internal request to {} without a valid service credential",
              request.getRequestURI());
        }
        response.setStatus(HttpStatus.FORBIDDEN.value());
        return;
      }
    }
    filterChain.doFilter(request, response);
  }
}
