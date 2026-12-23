package com.platform.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Validates platform JWTs and extracts the authenticated username.
 *
 * <p>The HMAC signing key is derived once at construction time, so handshakes validate tokens
 * without re-parsing the secret on every request. Every failure mode (missing, blank, malformed,
 * wrongly signed, expired, or a validly signed token without a subject) is reported the same way —
 * an empty {@link Optional} — because from the caller's perspective they all mean "not
 * authenticated".
 *
 * <p>The signing secret must be the same platform secret used by api-gateway and security-service,
 * which is what makes a token accepted here imply the caller already passed REST authentication.
 */
public class JwtTokenValidator {

  /**
   * The issuer claim every platform token must carry (SEC-07). Wire contract: must match
   * {@code JwtProvider.ISSUER} in security-service and the api-gateway filter.
   */
  public static final String ISSUER = "web-platform-for-games";

  /**
   * The audience claim every platform token must carry (SEC-07). Wire contract: must match
   * {@code JwtProvider.AUDIENCE} in security-service and the api-gateway filter.
   */
  public static final String AUDIENCE = "web-platform-for-games-api";

  /**
   * Seconds of clock drift tolerated when checking expiry and issued-at.
   */
  public static final long CLOCK_SKEW_SECONDS = 30L;

  private static final Logger logger = LoggerFactory.getLogger(JwtTokenValidator.class);

  /**
   * Signing key derived from the platform secret; immutable after construction.
   */
  private final SecretKey signingKey;

  /**
   * Constructs a validator for tokens signed with the given secret.
   *
   * <p>Fails fast at construction (application startup) rather than at the first handshake when the
   * secret is unusable.
   *
   * @param jwtSecret HMAC signing secret shared with api-gateway and security-service; must not be
   *     {@code null} or blank
   * @throws IllegalArgumentException if the secret is {@code null} or blank
   * @throws io.jsonwebtoken.security.WeakKeyException if the secret is too short for the platform's
   *     HS512 signing algorithm
   */
  public JwtTokenValidator(String jwtSecret) {

    boolean secretProvided = jwtSecret != null && !jwtSecret.isBlank();
    if (!secretProvided) {
      throw new IllegalArgumentException("JWT signing secret must not be null or blank");
    }

    byte[] secretBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
    this.signingKey = Keys.hmacShaKeyFor(secretBytes);
  }

  /**
   * Validates the token's signature and expiry and returns its subject (the username).
   *
   * @param token raw JWT; may be {@code null} or blank
   * @return the JWT subject, or empty when the token is missing, blank, malformed, expired, signed
   *     with a different secret, or carries no subject
   */
  public Optional<String> validate(String token) {

    return parseClaims(token)
        .map(Claims::getSubject)
        .filter(subject -> subject != null && !subject.isBlank());
  }

  /**
   * Validates the token's signature, issuer, audience and expiry and returns its claims, so
   * callers can read the {@code roles} claim (SEC-12) without re-parsing.
   *
   * @param token raw JWT; may be {@code null} or blank
   * @return the claims, or empty when the token is missing, blank, malformed, expired, signed
   *     with a different secret, or issued in the future
   */
  public Optional<Claims> parseClaims(String token) {

    boolean tokenPresent = token != null && !token.isBlank();
    if (!tokenPresent) {
      return Optional.empty();
    }

    try {
      JwtParser jwtParser =
          Jwts.parser()
              .verifyWith(signingKey)
              .requireIssuer(ISSUER)
              .requireAudience(AUDIENCE)
              .clockSkewSeconds(CLOCK_SKEW_SECONDS)
              .build();
      Jws<Claims> signedJwt = jwtParser.parseClaimsJws(token);
      Claims claims = signedJwt.getPayload();
      // JJWT does not reject tokens issued in the future; enforce it here
      // (beyond the clock-skew allowance).
      if (claims.getIssuedAt() != null
          && claims.getIssuedAt().getTime()
              > System.currentTimeMillis() + CLOCK_SKEW_SECONDS * 1000L) {
        return Optional.empty();
      }
      return Optional.of(claims);
    } catch (JwtException | IllegalArgumentException e) {
      // expired, bad signature, malformed - all mean "not authenticated";
      // the handshake interceptor logs the rejection at WARN level.
      String failureReason = e.getMessage();
      logger.debug("JWT validation failed: {}", failureReason);
      return Optional.empty();
    }
  }
}
