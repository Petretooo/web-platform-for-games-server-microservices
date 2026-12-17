package platform.common.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;

/**
 * Tests for {@link JwtHandshakeInterceptor}: a handshake must be accepted only with a valid {@code
 * ?token=} JWT (or {@code Authorization: Bearer} header), and the verified username must be
 * published as a session attribute. Everything else is rejected with HTTP 401.
 */
public class JwtHandshakeInterceptorTest {

  /**
   * HMAC secret shared by the interceptor's validator and the token builder.
   */
  private static final String SECRET =
      "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";

  /**
   * Secret used to sign a token that the interceptor must reject.
   */
  private static final String OTHER_SECRET =
      "anotherSecretThatIsAlsoLongEnoughForHs512SigningAlgorithmRequirements123456";

  /**
   * One hour in milliseconds; the lifetime of a valid and of an expired test token.
   */
  private static final long TOKEN_TTL_MILLIS = 3600_000L;

  /**
   * Username of the query-parameter happy-path token.
   */
  private static final String ALICE = "alice";

  /**
   * Username of the Authorization-header happy-path token.
   */
  private static final String BOB = "bob";

  /**
   * Username of the foreign token signed with the wrong secret.
   */
  private static final String MALLORY = "mallory";

  /**
   * WebSocket endpoint under handshake, without any query.
   */
  private static final String WS_URL = "http://localhost/tictactoe-ws";

  /**
   * Query string that carries the token parameter.
   */
  private static final String TOKEN_QUERY_STRING = "?token=";

  /**
   * Scheme prefix of the Authorization header, as sent by native clients.
   */
  private static final String BEARER_PREFIX = "Bearer ";

  private JwtHandshakeInterceptor interceptor;

  @BeforeEach
  void setUp() {

    JwtTokenValidator tokenValidator = new JwtTokenValidator(SECRET);
    interceptor = new JwtHandshakeInterceptor(tokenValidator);
  }

  /**
   * Builds a token signed with the test secret for the given subject.
   */
  private String token(String subject, long ttlMillis) {

    Date issuedAt = new Date();
    long expirationMillis = System.currentTimeMillis() + ttlMillis;
    Date expiration = new Date(expirationMillis);
    byte[] secretBytes = SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey signingKey = Keys.hmacShaKeyFor(secretBytes);

    return Jwts.builder()
        .setSubject(subject)
        .setIssuedAt(issuedAt)
        .setExpiration(expiration)
        .signWith(signingKey, SignatureAlgorithm.HS512)
        .compact();
  }

  /**
   * Mocks a handshake request for the given URL with empty headers.
   */
  private ServerHttpRequest request(String url) {

    ServerHttpRequest request = mock(ServerHttpRequest.class);
    URI requestUri = URI.create(url);
    when(request.getURI()).thenReturn(requestUri);
    HttpHeaders headers = new HttpHeaders();
    when(request.getHeaders()).thenReturn(headers);
    return request;
  }

  @Test
  void testValidTokenQueryParameterAccepted() {

    String validToken = token(ALICE, TOKEN_TTL_MILLIS);
    String requestUrl = WS_URL + TOKEN_QUERY_STRING + validToken;
    ServerHttpRequest request = request(requestUrl);
    ServerHttpResponse response = mock(ServerHttpResponse.class);
    Map<String, Object> attributes = new HashMap<>();

    boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

    assertTrue(accepted);
    Object storedUsername = attributes.get(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME);
    assertEquals(ALICE, storedUsername);
  }

  @Test
  void testAuthorizationHeaderBearerAccepted() {

    ServerHttpRequest request = mock(ServerHttpRequest.class);
    URI requestUri = URI.create(WS_URL);
    when(request.getURI()).thenReturn(requestUri);

    String bobToken = token(BOB, TOKEN_TTL_MILLIS);
    String authorizationHeaderValue = BEARER_PREFIX + bobToken;
    HttpHeaders headers = new HttpHeaders();
    headers.set(HttpHeaders.AUTHORIZATION, authorizationHeaderValue);
    when(request.getHeaders()).thenReturn(headers);

    ServerHttpResponse response = mock(ServerHttpResponse.class);
    Map<String, Object> attributes = new HashMap<>();

    boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

    assertTrue(accepted);
    Object storedUsername = attributes.get(JwtHandshakeInterceptor.SESSION_ATTRIBUTE_USERNAME);
    assertEquals(BOB, storedUsername);
  }

  @Test
  void testMissingTokenRejected() {

    ServerHttpRequest request = request(WS_URL);
    ServerHttpResponse response = mock(ServerHttpResponse.class);
    Map<String, Object> attributes = new HashMap<>();

    boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

    assertFalse(accepted);
    verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void testExpiredTokenRejected() {

    String expiredToken = token(ALICE, -TOKEN_TTL_MILLIS);
    String requestUrl = WS_URL + TOKEN_QUERY_STRING + expiredToken;
    ServerHttpRequest request = request(requestUrl);
    ServerHttpResponse response = mock(ServerHttpResponse.class);
    Map<String, Object> attributes = new HashMap<>();

    boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

    assertFalse(accepted);
    verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void testTokenSignedWithDifferentSecretRejected() {

    long expirationMillis = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
    Date expiration = new Date(expirationMillis);
    byte[] otherSecretBytes = OTHER_SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey otherSigningKey = Keys.hmacShaKeyFor(otherSecretBytes);
    String foreignToken =
        Jwts.builder()
            .setSubject(MALLORY)
            .setExpiration(expiration)
            .signWith(otherSigningKey, SignatureAlgorithm.HS512)
            .compact();

    String requestUrl = WS_URL + TOKEN_QUERY_STRING + foreignToken;
    ServerHttpRequest request = request(requestUrl);
    ServerHttpResponse response = mock(ServerHttpResponse.class);
    Map<String, Object> attributes = new HashMap<>();

    boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

    assertFalse(accepted);
    verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void testBlankTokenQueryParameterRejected() {

    String requestUrl = WS_URL + TOKEN_QUERY_STRING;
    ServerHttpRequest request = request(requestUrl);
    ServerHttpResponse response = mock(ServerHttpResponse.class);
    Map<String, Object> attributes = new HashMap<>();

    boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

    assertFalse(accepted);
    verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void testNullValidatorRejectedAtConstruction() {
    assertThrows(IllegalArgumentException.class, () -> new JwtHandshakeInterceptor(null));
  }
}
