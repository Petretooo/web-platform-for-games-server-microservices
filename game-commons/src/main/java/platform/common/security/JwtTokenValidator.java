package platform.common.security;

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

    boolean tokenPresent = token != null && !token.isBlank();
    if (!tokenPresent) {
      return Optional.empty();
    }

    try {
      JwtParser jwtParser = Jwts.parserBuilder().setSigningKey(signingKey).build();
      Jws<Claims> signedJwt = jwtParser.parseClaimsJws(token);
      Claims claims = signedJwt.getBody();
      String subject = claims.getSubject();
      return Optional.ofNullable(subject);
    } catch (JwtException | IllegalArgumentException e) {
      // expired, bad signature, malformed - all mean "not authenticated";
      // the handshake interceptor logs the rejection at WARN level.
      String failureReason = e.getMessage();
      logger.debug("JWT validation failed: {}", failureReason);
      return Optional.empty();
    }
  }
}
