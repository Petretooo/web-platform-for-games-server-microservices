package com.platform.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Tests for {@link AuthenticationFilter}: every route decision - public pass-through, forbidden
 * internal and admin paths, and bearer-token validation - must hold exactly as the gateway
 * enforces it in production.
 */
public class AuthenticationFilterTest {

  /**
   * Shared platform JWT secret for the tests; must be at least 512 bits for the HS512 signatures
   * the tests issue.
   */
  private static final String TEST_JWT_SECRET =
      "unit-test-jwt-signing-secret-well-over-the-64-byte-minimum-for-hs512";

  /**
   * Username embedded in the tokens the tests issue.
   */
  private static final String TEST_USERNAME = "alice";

  /**
   * Lifetime of a valid token, in milliseconds.
   */
  private static final long TOKEN_TTL_MILLIS = 3600_000L;

  /**
   * Prefix an authorization header must carry before the bearer token.
   */
  private static final String BEARER_PREFIX = "Bearer ";

  /**
   * Authorization header that is not a bearer header at all.
   */
  private static final String BASIC_AUTH_HEADER = "Basic dXNlcjpwYXNz";

  /**
   * Authorization header carrying a token that is not a valid JWT.
   */
  private static final String MALFORMED_TOKEN_HEADER = "Bearer not-a-jwt";

  /**
   * Public path that must pass through without a token.
   */
  private static final String PUBLIC_AUTH_PATH = "/api/v1/auth/tokens";

  /**
   * Internal credential path that must be forbidden even without a token.
   */
  private static final String INTERNAL_USERS_PATH = "/api/v1/internal/users/credentials";

  /**
   * User collection path whose bulk listing must be forbidden.
   */
  private static final String USERS_COLLECTION_PATH = "/api/v1/users";

  /**
   * User detail path whose deletion must be forbidden.
   */
  private static final String USER_DETAIL_PATH = "/api/v1/users/user-42";

  /**
   * Protected game path that requires a valid token.
   */
  private static final String PROTECTED_GAME_PATH = "/api/v1/tictactoe/rooms";

  /**
   * Aggregate statistics path that is public for GET only.
   */
  private static final String STATISTICS_PATH = "/api/v1/statistics";

  /**
   * Filter arguments; this filter carries no per-route properties.
   */
  private static final AuthenticationFilter.Config FILTER_CONFIG =
      new AuthenticationFilter.Config();

  /**
   * The filter under test, built with the shared test secret.
   */
  private AuthenticationFilter authenticationFilter;

  @BeforeEach
  void setUp() {
    authenticationFilter = new AuthenticationFilter(TEST_JWT_SECRET, problemDetailMapper());
  }

  @Test
  void testPublicAuthPathPassesThroughWithoutToken() {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.POST, PUBLIC_AUTH_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isTrue();
    ServerHttpResponse response = exchange.getResponse();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isNull();
  }

  @Test
  void testGetStatisticsPassesThroughWithoutToken() {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, STATISTICS_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isTrue();
    ServerHttpResponse response = exchange.getResponse();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isNull();
  }

  @Test
  void testPostStatisticsIsUnauthorized() {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.POST, STATISTICS_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    assertThat(statusCodeOf(exchange)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(recordingChain.isChainInvoked()).isFalse();
  }

  @Test
  void testGetOnPublicAuthPathIsUnauthorized() {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, PUBLIC_AUTH_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    assertThat(statusCodeOf(exchange)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(recordingChain.isChainInvoked()).isFalse();
  }

  @Test
  void testInternalCredentialPathIsForbidden() throws Exception {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, INTERNAL_USERS_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.FORBIDDEN);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
    assertThat(problemTypeOf(exchange)).isEqualTo("/errors/forbidden");
  }

  @Test
  void testBulkUserListingIsForbidden() {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, USERS_COLLECTION_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.FORBIDDEN);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void testUserDeletionIsForbidden() {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.DELETE, USER_DETAIL_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.FORBIDDEN);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void testMissingAuthorizationHeaderIsUnauthorized() throws Exception {

    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, PROTECTED_GAME_PATH, null);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.UNAUTHORIZED);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
    assertThat(problemTypeOf(exchange)).isEqualTo("/errors/unauthorized");
  }

  @Test
  void testNonBearerAuthorizationHeaderIsUnauthorized() {

    MockServerWebExchange exchange =
        exchangeFor(HttpMethod.GET, PROTECTED_GAME_PATH, BASIC_AUTH_HEADER);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.UNAUTHORIZED);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void testMalformedTokenIsUnauthorized() {

    MockServerWebExchange exchange =
        exchangeFor(HttpMethod.GET, PROTECTED_GAME_PATH, MALFORMED_TOKEN_HEADER);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.UNAUTHORIZED);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void testExpiredTokenIsUnauthorized() {

    String expiredToken = expiredToken();
    String bearerHeader = BEARER_PREFIX + expiredToken;
    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, PROTECTED_GAME_PATH, bearerHeader);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    HttpStatusCode responseStatus = statusCodeOf(exchange);
    assertThat(responseStatus).isEqualTo(HttpStatus.UNAUTHORIZED);
    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void testTokenWithoutIssuerOrAudienceIsRejected() {

    String bearerHeader = BEARER_PREFIX + tokenWithoutClaims();
    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, PROTECTED_GAME_PATH, bearerHeader);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    assertThat(statusCodeOf(exchange)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(recordingChain.isChainInvoked()).isFalse();
  }

  @Test
  void testValidBearerTokenPassesThrough() {

    String validToken = validToken();
    String bearerHeader = BEARER_PREFIX + validToken;
    MockServerWebExchange exchange = exchangeFor(HttpMethod.GET, PROTECTED_GAME_PATH, bearerHeader);
    RecordingGatewayFilterChain recordingChain = new RecordingGatewayFilterChain();
    GatewayFilter filter = authenticationFilter.apply(FILTER_CONFIG);

    filter.filter(exchange, recordingChain).block();

    boolean chainInvoked = recordingChain.isChainInvoked();
    assertThat(chainInvoked).isTrue();
    ServerHttpResponse response = exchange.getResponse();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isNull();
  }

  @Test
  void testGetConfigClassReturnsConfigType() {

    Class<AuthenticationFilter.Config> configClass = authenticationFilter.getConfigClass();

    assertThat(configClass).isEqualTo(AuthenticationFilter.Config.class);
  }

  private static String validToken() {

    long expirationMillis = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
    Date expiration = new Date(expirationMillis);
    byte[] secretBytes = TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey signingKey = Keys.hmacShaKeyFor(secretBytes);

    return Jwts.builder()
        .subject(TEST_USERNAME)
        .issuer("web-platform-for-games")
        .claim("aud", "web-platform-for-games-api")
        .expiration(expiration)
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  private static String expiredToken() {

    long expiredMillis = System.currentTimeMillis() - TOKEN_TTL_MILLIS;
    Date expiration = new Date(expiredMillis);
    byte[] secretBytes = TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey signingKey = Keys.hmacShaKeyFor(secretBytes);

    return Jwts.builder()
        .subject(TEST_USERNAME)
        .issuer("web-platform-for-games")
        .claim("aud", "web-platform-for-games-api")
        .expiration(expiration)
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  private static String tokenWithoutClaims() {

    long expirationMillis = System.currentTimeMillis() + TOKEN_TTL_MILLIS;
    Date expiration = new Date(expirationMillis);
    byte[] secretBytes = TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8);
    SecretKey signingKey = Keys.hmacShaKeyFor(secretBytes);

    return Jwts.builder()
        .subject(TEST_USERNAME)
        .expiration(expiration)
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  private static MockServerWebExchange exchangeFor(
      HttpMethod method, String path, String authorizationHeader) {

    MockServerHttpRequest.BaseBuilder<?> requestBuilder;
    if (HttpMethod.DELETE.equals(method)) {
      requestBuilder = MockServerHttpRequest.delete(path);
    } else if (HttpMethod.POST.equals(method)) {
      requestBuilder = MockServerHttpRequest.post(path);
    } else {
      requestBuilder = MockServerHttpRequest.get(path);
    }

    boolean headerPresent = authorizationHeader != null;
    if (headerPresent) {
      requestBuilder.header(HttpHeaders.AUTHORIZATION, authorizationHeader);
    }

    MockServerHttpRequest request = requestBuilder.build();
    return MockServerWebExchange.from(request);
  }

  private static String problemTypeOf(MockServerWebExchange exchange) throws Exception {

    ServerHttpResponse response = exchange.getResponse();
    assertThat(response.getHeaders().getContentType().toString())
        .startsWith("application/problem+json");
    String body =
        ((org.springframework.mock.http.server.reactive.MockServerHttpResponse) response)
            .getBodyAsString()
            .block();
    JsonNode problem = problemDetailMapper().readTree(body);
    assertThat(problem.get("requestId").asText()).isNotBlank();
    return problem.get("type").asText();
  }

  private static HttpStatusCode statusCodeOf(MockServerWebExchange exchange) {

    ServerHttpResponse response = exchange.getResponse();
    HttpStatusCode responseStatus = response.getStatusCode();
    return responseStatus;
  }

  /**
   * Gateway filter chain that records whether the filter passed the exchange downstream.
   */
  private static final class RecordingGatewayFilterChain implements GatewayFilterChain {

    private boolean chainInvoked;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange) {
      chainInvoked = true;
      return Mono.empty();
    }

    private boolean isChainInvoked() {
      return chainInvoked;
    }
  }

  private static ObjectMapper problemDetailMapper() {

    ObjectMapper mapper = new ObjectMapper();
    mapper.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class);
    return mapper;
  }
}
