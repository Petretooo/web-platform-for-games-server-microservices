package com.platform.security.service.jwt;

import com.platform.security.service.userdetails.UserPrincipal;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Issues and validates the platform JWTs (HS512, shared secret with the api-gateway).
 *
 * <p>platform.app.jwtExpiration is expressed in MILLISECONDS (86400000 = 24h). The previous
 * implementation multiplied it by 1000 again, which made tokens valid for ~1000 days; that unit bug
 * is fixed here.
 *
 * <p>Token lifecycle (SEC-07): every issued token carries the platform issuer and audience
 * claims, and validation requires them (plus a non-blank subject) in addition to the signature
 * and expiry. A small clock-skew allowance absorbs clock drift between issuer and validators.
 * Tokens are stateless: there is no revocation list, so a leaked token stays usable until it
 * expires - the 24h lifetime bounds that window.
 */
@Component
public class JwtProvider {

  /**
   * The issuer claim of every platform token. Wire contract: must match the validators in
   * game-commons and api-gateway.
   */
  public static final String ISSUER = "web-platform-for-games";

  /**
   * The audience claim of every platform token. Wire contract: must match the validators in
   * game-commons and api-gateway.
   */
  public static final String AUDIENCE = "web-platform-for-games-api";

  /**
   * Seconds of clock drift tolerated when checking expiry and issued-at.
   */
  public static final long CLOCK_SKEW_SECONDS = 30L;

  /**
   * The logger reporting the rejected tokens.
   */
  private static final Logger logger = LoggerFactory.getLogger(JwtProvider.class);

  /**
   * The shared signing secret, overridden by JWT_SECRET in any real deployment.
   */
  @Value("${platform.app.jwtSecret}")
  private String jwtSecret;

  /**
   * The token lifetime in milliseconds.
   */
  @Value("${platform.app.jwtExpiration}")
  private long jwtExpiration;

  /**
   * Signing key derived once at startup, so validation fails fast on an unusable secret
   * instead of at the first request.
   */
  private SecretKey signingKey;

  @PostConstruct
  void initializeSigningKey() {
    if (jwtSecret == null || jwtSecret.isBlank()) {
      throw new IllegalArgumentException("JWT signing secret must not be null or blank");
    }
    this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Issues a token for the authenticated principal: subject = username, issued now, expiring after
   * the configured lifetime, carrying the platform issuer and audience and the principal's
   * authorities as the {@code roles} claim (SEC-12). The claim is a snapshot at sign-in: a role
   * change takes effect at the next sign-in, never mid-session.
   *
   * @param authentication the authentication whose principal carries the username
   * @return the signed platform JWT
   */
  // JJWT's builder takes java.util.Date; java.time has no equivalent API
  // (CI-04 PMD suppression).
  @SuppressWarnings("PMD.ReplaceJavaUtilDate")
  public String generateJwtToken(Authentication authentication) {

    if (!(authentication.getPrincipal() instanceof UserPrincipal userPrincipal)) {
      throw new IllegalArgumentException("Authentication principal is not a UserPrincipal");
    }

    // Only role authorities belong in the claim; Spring Security also
    // adds internal markers such as FACTOR_PASSWORD.
    java.util.List<String> roles =
        authentication.getAuthorities().stream()
            .map(org.springframework.security.core.GrantedAuthority::getAuthority)
            .filter(authority -> authority.startsWith("ROLE_"))
            .toList();

    Date issuedAt = new Date();
    Date expiration = new Date(System.currentTimeMillis() + jwtExpiration);

    return Jwts.builder()
        .subject(userPrincipal.getUsername())
        .issuer(ISSUER)
        .claim("aud", AUDIENCE)
        .claim("roles", roles)
        .issuedAt(issuedAt)
        .expiration(expiration)
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  /**
   * Validates a token against the signing key, its issuer, audience, subject and expiry; every
   * rejection is logged and reported as false.
   *
   * @param authToken the token carried by the request
   * @return true when the token is valid, false otherwise
   */
  public boolean validateJwtToken(String authToken) {

    try {
      String subject = parseClaims(authToken).getSubject();
      return subject != null && !subject.isBlank();
    } catch (JwtException | IllegalArgumentException exception) {
      // Expired, premature, malformed, wrongly signed, or wrong issuer/audience/subject -
      // all mean "not authenticated".
      if (logger.isErrorEnabled()) {
        logger.error("Invalid JWT token -> Message: {}", exception.getMessage());
      }
    }

    return false;
  }

  /**
   * Reads the username (the subject) out of a valid token.
   *
   * @param token the token carrying the subject
   * @return the username the token was issued for
   * @throws JwtException when the token is invalid or carries no subject
   */
  public String getUserNameFromJwtToken(String token) {

    String subject = parseClaims(token).getSubject();
    if (subject == null || subject.isBlank()) {
      throw new JwtException("JWT subject is missing");
    }
    return subject;
  }

  private Claims parseClaims(String token) {
    Claims claims =
        Jwts.parser()
            .verifyWith(signingKey)
            .requireIssuer(ISSUER)
            .requireAudience(AUDIENCE)
            .clockSkewSeconds(CLOCK_SKEW_SECONDS)
            .build()
            .parseClaimsJws(token)
            .getPayload();
    // JJWT does not reject tokens issued in the future; enforce it here
    // (beyond the clock-skew allowance) so a not-yet-issued token is
    // never accepted.
    if (claims.getIssuedAt() != null
        && claims.getIssuedAt().getTime()
            > System.currentTimeMillis() + CLOCK_SKEW_SECONDS * 1000L) {
      throw new JwtException("JWT issued in the future");
    }
    return claims;
  }
}
