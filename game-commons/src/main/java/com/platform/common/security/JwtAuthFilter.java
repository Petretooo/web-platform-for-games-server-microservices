package com.platform.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates REST requests carrying a platform JWT.
 *
 * <p>A valid {@code Authorization: Bearer} token binds the verified username (the JWT subject) to
 * the {@link SecurityContext} for the request, so handlers resolve the actor from the verified
 * principal instead of trusting client-supplied user ids or usernames. A present-but-invalid token
 * is rejected with 401. Requests without a token pass through unauthenticated: service-to-service
 * calls (multiplayer services checking games) carry no token, and user-scoped handlers enforce
 * 401/403 through {@link AuthenticatedUser} when no principal is bound.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(JwtAuthFilter.class);

  private static final String BEARER_PREFIX = "Bearer ";

  private final JwtTokenValidator tokenValidator;

  public JwtAuthFilter(JwtTokenValidator tokenValidator) {
    this.tokenValidator = tokenValidator;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    String bearerToken = extractBearerToken(request);
    if (bearerToken != null) {
      Optional<io.jsonwebtoken.Claims> claims = tokenValidator.parseClaims(bearerToken);
      if (claims.isEmpty() || claims.get().getSubject() == null) {
        logger.warn("Rejected REST request: invalid JWT");
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        return;
      }
      // SEC-12: restore the roles claim as authorities so method security
      // (@PreAuthorize) can enforce them. Tokens issued before SEC-12
      // carry no claim and bind with no authorities.
      java.util.List<?> roleNames = claims.get().get("roles", java.util.List.class);
      List<org.springframework.security.core.GrantedAuthority> authorities =
          roleNames == null
              ? List.<org.springframework.security.core.GrantedAuthority>of()
              : roleNames.stream()
                  .filter(value -> value instanceof String)
                  .map(value -> (String) value)
                  .map(name ->
                      (org.springframework.security.core.GrantedAuthority)
                          new org.springframework.security.core.authority.SimpleGrantedAuthority(
                              name))
                  .toList();
      SecurityContextHolder.getContext()
          .setAuthentication(
              new UsernamePasswordAuthenticationToken(
                  claims.get().getSubject(), null, authorities));
    }

    try {
      filterChain.doFilter(request, response);
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  private String extractBearerToken(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    return switch (header) {
      case null -> null;
      case String value when value.startsWith(BEARER_PREFIX) ->
          value.substring(BEARER_PREFIX.length());
      default -> null;
    };
  }
}
