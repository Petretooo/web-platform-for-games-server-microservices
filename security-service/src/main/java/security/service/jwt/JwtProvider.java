package security.service.jwt;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SecurityException;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import security.service.userdetails.UserPrinciple;

/**
 * Issues and validates the platform JWTs (HS512, shared secret with the api-gateway).
 *
 * <p>platform.app.jwtExpiration is expressed in MILLISECONDS (86400000 = 24h). The previous
 * implementation multiplied it by 1000 again, which made tokens valid for ~1000 days; that unit bug
 * is fixed here.
 */
@Component
public class JwtProvider {

  /**
   * The signature algorithm of the platform tokens; the secret must be at least 512 bits.
   */
  private static final SignatureAlgorithm SIGNATURE_ALGORITHM = SignatureAlgorithm.HS512;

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
   * Derives the signing key from the shared secret.
   *
   * @return the HS512 signing key
   */
  private Key getSigningKey() {

    Key signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    return signingKey;
  }

  /**
   * Issues a token for the authenticated principal: subject = username, issued now, expiring after
   * the configured lifetime.
   *
   * @param authentication the authentication whose principal carries the username
   * @return the signed platform JWT
   */
  public String generateJwtToken(Authentication authentication) {

    UserPrinciple userPrincipal = (UserPrinciple) authentication.getPrincipal();

    Date issuedAt = new Date();
    Date expiration = new Date(System.currentTimeMillis() + jwtExpiration);

    String jwtToken =
        Jwts.builder()
            .setSubject(userPrincipal.getUsername())
            .setIssuedAt(issuedAt)
            .setExpiration(expiration)
            .signWith(getSigningKey(), SIGNATURE_ALGORITHM)
            .compact();
    return jwtToken;
  }

  /**
   * Validates a token against the signing key; every rejection is logged and reported as false.
   *
   * @param authToken the token carried by the request
   * @return true when the token is valid, false otherwise
   */
  public boolean validateJwtToken(String authToken) {

    try {
      Jwts.parserBuilder().setSigningKey(getSigningKey()).build().parseClaimsJws(authToken);
      return true;
    } catch (ExpiredJwtException exception) {
      logger.error("Expired JWT token -> Message: {}", exception.getMessage());
    } catch (UnsupportedJwtException exception) {
      logger.error("Unsupported JWT token -> Message: {}", exception.getMessage());
    } catch (MalformedJwtException exception) {
      logger.error("Invalid JWT token -> Message: {}", exception.getMessage());
    } catch (SecurityException | IllegalArgumentException exception) {
      logger.error("Invalid JWT signature or claims -> Message: {}", exception.getMessage());
    }

    return false;
  }

  /**
   * Reads the username (the subject) out of a valid token.
   *
   * @param token the token carrying the subject
   * @return the username the token was issued for
   */
  public String getUserNameFromJwtToken(String token) {

    String username =
        Jwts.parserBuilder()
            .setSigningKey(getSigningKey())
            .build()
            .parseClaimsJws(token)
            .getBody()
            .getSubject();
    return username;
  }
}
