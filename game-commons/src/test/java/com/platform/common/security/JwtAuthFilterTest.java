package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Tests for {@link JwtAuthFilter}: a valid token binds the verified username to the security
 * context, an invalid token is rejected with 401 without continuing the chain, and a missing
 * token passes through unauthenticated.
 */
class JwtAuthFilterTest {

  private static final String SECRET =
      "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";

  private static final String ALICE = "alice";

  @Mock private HttpServletRequest request;

  @Mock private HttpServletResponse response;

  @Mock private FilterChain filterChain;

  private JwtAuthFilter filter;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    filter = new JwtAuthFilter(new JwtTokenValidator(SECRET));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void validTokenBindsPrincipalAndContinuesChain() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Bearer " + validToken(ALICE));
    doAnswer(
            invocation -> {
              assertEquals(Optional.of(ALICE), AuthenticatedUser.currentUsername());
              return null;
            })
        .when(filterChain)
        .doFilter(any(), any());

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    assertTrue(SecurityContextHolder.getContext().getAuthentication() == null);
  }

  @Test
  void validTokenBindsRolesClaimAsAuthorities() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Bearer " + validTokenWithRoles(ALICE));
    doAnswer(
            invocation -> {
              assertEquals(
                  java.util.List.of("ROLE_ADMIN"),
                  SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                      .map(org.springframework.security.core.GrantedAuthority::getAuthority)
                      .toList());
              return null;
            })
        .when(filterChain)
        .doFilter(any(), any());

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
  }

  @Test
  void invalidTokenIsRejectedWith401() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Bearer not-a-jwt");

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.UNAUTHORIZED.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void expiredTokenIsRejectedWith401() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Bearer " + expiredToken(ALICE));

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.UNAUTHORIZED.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void tokenSignedWithDifferentSecretIsRejectedWith401() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Bearer " + foreignToken(ALICE));

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.UNAUTHORIZED.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void blankBearerTokenIsRejectedWith401() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Bearer ");

    filter.doFilter(request, response, filterChain);

    verify(response).setStatus(HttpStatus.UNAUTHORIZED.value());
    verify(filterChain, never()).doFilter(any(), any());
  }

  @Test
  void nonBearerAuthorizationHeaderPassesThroughUnauthenticated() throws Exception {
    when(request.getHeader("Authorization")).thenReturn("Basic dXNlcjpwYXNz");

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    verify(response, never()).setStatus(org.mockito.ArgumentMatchers.anyInt());
  }

  @Test
  void missingTokenPassesThroughUnauthenticated() throws Exception {
    when(request.getHeader("Authorization")).thenReturn(null);

    filter.doFilter(request, response, filterChain);

    verify(filterChain).doFilter(request, response);
    verify(response, never()).setStatus(org.mockito.ArgumentMatchers.anyInt());
  }

  private String validToken(String subject) {
    return token(subject, java.util.List.of());
  }

  private String validTokenWithRoles(String subject) {
    return token(subject, java.util.List.of("ROLE_ADMIN"));
  }

  private String token(String subject, java.util.List<String> roles) {
    return token(SECRET, subject, roles, System.currentTimeMillis() + 3600_000L);
  }

  private String expiredToken(String subject) {
    return token(SECRET, subject, java.util.List.of(), System.currentTimeMillis() - 3600_000L);
  }

  private String foreignToken(String subject) {
    return token(
        "a-different-secret-that-is-also-well-over-the-64-byte-minimum-for-hs512-signing",
        subject,
        java.util.List.of(),
        System.currentTimeMillis() + 3600_000L);
  }

  private String token(
      String secret, String subject, java.util.List<String> roles, long expirationMillis) {
    SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    return Jwts.builder()
        .subject(subject)
        .issuer(JwtTokenValidator.ISSUER)
        .claim("aud", JwtTokenValidator.AUDIENCE)
        .claim("roles", roles)
        .issuedAt(new Date())
        .expiration(new Date(expirationMillis))
        .signWith(key)
        .compact();
  }
}
