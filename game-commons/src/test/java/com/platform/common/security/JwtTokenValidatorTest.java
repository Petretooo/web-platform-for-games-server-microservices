package com.platform.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link JwtTokenValidator}: every failure mode (missing, blank, malformed, wrongly
 * signed, expired, subjectless) must yield an empty result, and only a valid token yields its
 * subject.
 */
public class JwtTokenValidatorTest {

  /**
   * HMAC secret shared by the validator under test and the token builder.
   */
  private static final String SECRET =
      "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";

  /**
   * Secret used to sign a token that the validator under test must reject.
   */
  private static final String OTHER_SECRET =
      "anotherSecretThatIsAlsoLongEnoughForHs512SigningAlgorithmRequirements123456";

  /**
   * One hour in milliseconds; the lifetime of a valid and of an expired test token.
   */
  private static final long TOKEN_TTL_MILLIS = 3600_000L;

  /**
   * Username carried by the happy-path token.
   */
  private static final String ALICE = "alice";

  /**
   * Username of the foreign token signed with the wrong secret.
   */
  private static final String MALLORY = "mallory";

  /**
   * A string that is not a JWT at all.
   */
  private static final String MALFORMED_TOKEN = "not-a-jwt";

  /**
   * Empty-string input; must be rejected as invalid.
   */
  private static final String EMPTY_INPUT = "";

  /**
   * Whitespace-only input; must be rejected as invalid.
   */
  private static final String BLANK_INPUT = "   ";

  private JwtTokenValidator validator;

  @BeforeEach
  void setUp() {
    validator = new JwtTokenValidator(SECRET);
  }

  private String token(String subject, long ttlMillis) {

    Date issuedAt = new Date();
    long expirationMillis = System.currentTimeMillis() + ttlMillis;
    Date expiration = new Date(expirationMillis);
    byte[] secretBytes = SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey signingKey = Keys.hmacShaKeyFor(secretBytes);

    return Jwts.builder()
        .subject(subject)
        .issuer(JwtTokenValidator.ISSUER)
        .claim("aud", JwtTokenValidator.AUDIENCE)
        .issuedAt(issuedAt)
        .expiration(expiration)
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  private String tokenWithClaims(String subject, String issuer, String audience) {

    Date expiration = new Date(System.currentTimeMillis() + TOKEN_TTL_MILLIS);
    SecretKey signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    return Jwts.builder()
        .subject(subject)
        .issuer(issuer)
        .claim("aud", audience)
        .expiration(expiration)
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  @Test
  void testValidTokenYieldsSubject() {

    String validToken = token(ALICE, TOKEN_TTL_MILLIS);
    Optional<String> username = validator.validate(validToken);
    Optional<String> expectedUsername = Optional.of(ALICE);

    assertEquals(expectedUsername, username);
  }

  @Test
  void testNullTokenYieldsEmpty() {

    Optional<String> username = validator.validate(null);
    boolean resultIsEmpty = username.isEmpty();

    assertTrue(resultIsEmpty);
  }

  @Test
  void testBlankTokenYieldsEmpty() {

    Optional<String> emptyInputResult = validator.validate(EMPTY_INPUT);
    Optional<String> blankInputResult = validator.validate(BLANK_INPUT);
    boolean emptyInputResultIsEmpty = emptyInputResult.isEmpty();
    boolean blankInputResultIsEmpty = blankInputResult.isEmpty();

    assertTrue(emptyInputResultIsEmpty);
    assertTrue(blankInputResultIsEmpty);
  }

  @Test
  void testMalformedTokenYieldsEmpty() {

    Optional<String> username = validator.validate(MALFORMED_TOKEN);
    boolean resultIsEmpty = username.isEmpty();

    assertTrue(resultIsEmpty);
  }

  @Test
  void testExpiredTokenYieldsEmpty() {

    String expiredToken = token(ALICE, -TOKEN_TTL_MILLIS);
    Optional<String> username = validator.validate(expiredToken);
    boolean resultIsEmpty = username.isEmpty();

    assertTrue(resultIsEmpty);
  }

  @Test
  void testTokenSignedWithDifferentSecretYieldsEmpty() {

    long expirationMillis = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
    Date expiration = new Date(expirationMillis);
    byte[] otherSecretBytes = OTHER_SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey otherSigningKey = Keys.hmacShaKeyFor(otherSecretBytes);
    String foreignToken =
        Jwts.builder()
            .subject(MALLORY)
            .expiration(expiration)
            .signWith(otherSigningKey, Jwts.SIG.HS512)
            .compact();

    Optional<String> username = validator.validate(foreignToken);
    boolean resultIsEmpty = username.isEmpty();

    assertTrue(resultIsEmpty);
  }

  @Test
  void testTokenWithoutSubjectYieldsEmpty() {

    long expirationMillis = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
    Date expiration = new Date(expirationMillis);
    byte[] secretBytes = SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey signingKey = Keys.hmacShaKeyFor(secretBytes);
    String subjectlessToken =
        Jwts.builder().expiration(expiration).signWith(signingKey, Jwts.SIG.HS512).compact();

    Optional<String> username = validator.validate(subjectlessToken);
    boolean resultIsEmpty = username.isEmpty();

    assertTrue(resultIsEmpty);
  }

  @Test
  void testTokenWithWrongIssuerOrAudienceYieldsEmpty() {

    Optional<String> wrongIssuer =
        validator.validate(tokenWithClaims(ALICE, "someone-else", JwtTokenValidator.AUDIENCE));
    Optional<String> wrongAudience =
        validator.validate(tokenWithClaims(ALICE, JwtTokenValidator.ISSUER, "someone-else"));

    assertTrue(wrongIssuer.isEmpty());
    assertTrue(wrongAudience.isEmpty());
  }

  @Test
  void testTokenWithoutIssuerOrAudienceYieldsEmpty() {

    Date expiration = new Date(System.currentTimeMillis() + TOKEN_TTL_MILLIS);
    SecretKey signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    String bareToken =
        Jwts.builder()
            .subject(ALICE)
            .expiration(expiration)
            .signWith(signingKey, Jwts.SIG.HS512)
            .compact();

    assertTrue(validator.validate(bareToken).isEmpty());
  }

  @Test
  void testBlankSecretRejectedAtConstruction() {

    assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator(null));
    assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator(EMPTY_INPUT));
    assertThrows(IllegalArgumentException.class, () -> new JwtTokenValidator(BLANK_INPUT));
  }
}
