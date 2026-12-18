package security.service.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.SignatureException;
import io.jsonwebtoken.security.Keys;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import security.service.userdetails.UserPrinciple;

/**
 * Contract tests for the platform JWTs: HS512, subject = username,
 * lifetime = platform.app.jwtExpiration (milliseconds).
 */
class JwtProviderTest {

  // Same shape as the dev default in application.ymls: >= 64 bytes for HS512.
  private static final String SECRET =
      "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";
  private static final String OTHER_SECRET =
      "aDifferentSecretThatIsAlsoLongEnoughForHs512SigningButNotTheSameOneAtAll1234567890";

  private static final String USERNAME = "petar";
  private static final long HOUR_MS = 3_600_000L;

  private JwtProvider jwtProvider;

  @BeforeEach
  void setUp() {
    jwtProvider = new JwtProvider();
    ReflectionTestUtils.setField(jwtProvider, "jwtSecret", SECRET);
    ReflectionTestUtils.setField(jwtProvider, "jwtExpiration", HOUR_MS);
  }

  private Authentication authentication(String username) {
    UserPrinciple principal =
        new UserPrinciple(
            "user-id-1", username, username + "@example.com", "hashed-password", List.of());
    return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
  }

  @Test
  void generatedTokenIsValidAndCarriesUsernameAsSubject() {
    String token = jwtProvider.generateJwtToken(authentication(USERNAME));

    assertTrue(jwtProvider.validateJwtToken(token));
    assertEquals(USERNAME, jwtProvider.getUserNameFromJwtToken(token));
  }

  @Test
  void tokenLifetimeMatchesConfiguredExpiration() {
    String token = jwtProvider.generateJwtToken(authentication(USERNAME));

    Claims claims =
        Jwts.parserBuilder()
            .setSigningKey(
                Keys.hmacShaKeyFor(SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            .build()
            .parseClaimsJws(token)
            .getBody();

    // Both iat and exp are whole seconds; the difference is exact.
    assertEquals(
        HOUR_MS / 1000,
        claims.getExpiration().getTime() / 1000 - claims.getIssuedAt().getTime() / 1000);
  }

  @Test
  void expiredTokenIsRejected() {
    ReflectionTestUtils.setField(jwtProvider, "jwtExpiration", -1000L);
    String token = jwtProvider.generateJwtToken(authentication(USERNAME));

    assertFalse(jwtProvider.validateJwtToken(token));
  }

  @Test
  void tamperedTokenIsRejected() {
    String token = jwtProvider.generateJwtToken(authentication(USERNAME));

    // Flip a character in the middle of the signature segment (the last base64url
    // char may carry only padding bits, so the middle is the reliable spot).
    String[] parts = token.split("\\.");
    char middle = parts[2].charAt(parts[2].length() / 2);
    char flipped = middle == 'a' ? 'b' : 'a';
    String tampered =
        parts[0]
            + "."
            + parts[1]
            + "."
            + parts[2].substring(0, parts[2].length() / 2)
            + flipped
            + parts[2].substring(parts[2].length() / 2 + 1);

    assertFalse(jwtProvider.validateJwtToken(tampered));
  }

  @Test
  void tokenSignedWithDifferentSecretIsRejected() {
    String foreignToken =
        Jwts.builder()
            .setSubject(USERNAME)
            .signWith(
                Keys.hmacShaKeyFor(OTHER_SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                SignatureAlgorithm.HS512)
            .compact();

    assertFalse(jwtProvider.validateJwtToken(foreignToken));
    assertThrows(SignatureException.class, () -> jwtProvider.getUserNameFromJwtToken(foreignToken));
  }

  @Test
  void malformedTokenIsRejected() {
    assertFalse(jwtProvider.validateJwtToken("this.is.not.a.jwt"));
    assertFalse(jwtProvider.validateJwtToken(""));
    assertFalse(jwtProvider.validateJwtToken(null));
  }
}
