package com.platform.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.GatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Gateway filter enforcing JWT authentication on all API routes.
 *
 * <p>Public paths: POST /api/v1/auth/tokens (sign-in), POST /api/v1/auth/registrations
 * (sign-up) and GET /api/v1/statistics (aggregate game-popularity counters, no personal data);
 * every other auth path, including GET /api/v1/auth/me, requires a token
 *
 * <p>Blocked paths: /api/v1/internal/** (service-to-service credentials; those calls go
 * through Eureka directly and never arrive via the gateway), GET /api/v1/users (bulk user
 * listing) and DELETE /api/v1/users/** (admin ops)
 *
 * <p>Everything else: requires a valid "Authorization: Bearer &lt;jwt&gt;" header signed with
 * the shared platform JWT secret (same secret security-service issues tokens with).
 */
@Component
public class AuthenticationFilter implements GatewayFilterFactory<AuthenticationFilter.Config> {

  /**
   * Prefix an authorization header must carry before the bearer token itself.
   */
  private static final String BEARER_PREFIX = "Bearer ";

  /**
   * The issuer claim every platform token must carry (SEC-07). Wire contract: must match
   * {@code JwtProvider.ISSUER} in security-service and {@code JwtTokenValidator.ISSUER} in
   * game-commons.
   */
  private static final String ISSUER = "web-platform-for-games";

  /**
   * The audience claim every platform token must carry (SEC-07). Wire contract: must match
   * {@code JwtProvider.AUDIENCE} in security-service and {@code JwtTokenValidator.AUDIENCE} in
   * game-commons.
   */
  private static final String AUDIENCE = "web-platform-for-games-api";

  /**
   * Seconds of clock drift tolerated when checking expiry and issued-at.
   */
  private static final long CLOCK_SKEW_SECONDS = 30L;

  /**
   * Path of the sign-in endpoint; public so a token can be obtained without one.
   */
  private static final String SIGN_IN_PATH = "/api/v1/auth/tokens";

  /**
   * Path of the sign-up endpoint; public so a new account can be created without a token.
   */
  private static final String SIGN_UP_PATH = "/api/v1/auth/registrations";

  /**
   * Path of the aggregate statistics endpoint; public (GET only) so the stats page shows game
   * popularity to logged-out visitors. The payload is popularity counters only, no personal data.
   */
  private static final String STATISTICS_PATH = "/api/v1/statistics";

  /**
   * Prefix of the internal credential endpoints that return password hashes; those calls go
   * through Eureka service names and never arrive via the com.platform.gateway.
   */
  private static final String INTERNAL_PATH_PREFIX = "/api/v1/internal/";

  /**
   * Path of the user collection; bulk listing and admin deletion are blocked externally.
   */
  private static final String USERS_PATH = "/api/v1/users";

  /**
   * Signing key derived from the shared platform JWT secret; fixed after construction.
   */
  private final SecretKey signingKey;

  private final ObjectMapper objectMapper;

  /**
   * Constructs the filter for the shared platform JWT secret, deriving the HMAC signing key once
   * so every route's filter validates tokens with the same key.
   *
   * @param jwtSecret signing secret security-service issues tokens with; must be at least 512
   *     bits for the HS512 signatures it produces
   * @param objectMapper the JSON serializer writing the ProblemDetail error bodies
   */
  public AuthenticationFilter(
      @Value("${platform.app.jwtSecret}") String jwtSecret, ObjectMapper objectMapper) {

    byte[] secretBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
    this.signingKey = Keys.hmacShaKeyFor(secretBytes);
    this.objectMapper = objectMapper;
  }

  /**
   * Builds the filter applied to one route: public auth paths pass through, internal credential
   * and user-admin paths are forbidden, everything else requires a valid bearer token.
   *
   * @param config per-route filter arguments; this factory needs none
   * @return the gateway filter enforcing authentication
   */
  @Override
  public GatewayFilter apply(Config config) {
    return (exchange, chain) -> {
      ServerHttpRequest request = exchange.getRequest();
      ServerHttpResponse response = exchange.getResponse();
      String path = request.getURI().getRawPath();
      HttpMethod method = request.getMethod();

      boolean publicAuthPath =
          HttpMethod.POST.equals(method)
              && (SIGN_IN_PATH.equals(path) || SIGN_UP_PATH.equals(path));
      if (publicAuthPath) {
        return chain.filter(exchange);
      }

      boolean publicStatisticsPath = HttpMethod.GET.equals(method) && STATISTICS_PATH.equals(path);
      if (publicStatisticsPath) {
        return chain.filter(exchange);
      }

      boolean internalCredentialPath = path.startsWith(INTERNAL_PATH_PREFIX);
      if (internalCredentialPath) {
        return respondForbidden(exchange);
      }

      boolean bulkUserListing = USERS_PATH.equals(path) && HttpMethod.GET.equals(method);
      if (bulkUserListing) {
        return respondForbidden(exchange);
      }

      boolean userAdminDeletion = path.startsWith(USERS_PATH) && HttpMethod.DELETE.equals(method);
      if (userAdminDeletion) {
        return respondForbidden(exchange);
      }

      boolean authenticated = isAuthenticated(request);
      if (!authenticated) {
        ProblemDetail problem =
            GatewayProblemDetails.of(
                HttpStatus.UNAUTHORIZED,
                "unauthorized",
                "Unauthorized",
                "Authentication is required.",
                exchange);
        return GatewayProblemDetails.write(exchange, problem, objectMapper);
      }
      return chain.filter(exchange);
    };
  }

  private boolean isAuthenticated(ServerHttpRequest request) {

    String authorizationHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    // Guarded switch pattern: only a Bearer header carries a token.
    String bearerToken =
        switch (authorizationHeader) {
          case null -> null;
          case String header when header.startsWith(BEARER_PREFIX) ->
              header.substring(BEARER_PREFIX.length());
          default -> null;
        };
    if (bearerToken == null) {
      return false;
    }

    JwtParser tokenParser =
        Jwts.parser()
            .verifyWith(signingKey)
            .requireIssuer(ISSUER)
            .requireAudience(AUDIENCE)
            .clockSkewSeconds(CLOCK_SKEW_SECONDS)
            .build();
    try {
      io.jsonwebtoken.Claims claims = tokenParser.parseClaimsJws(bearerToken).getPayload();
      // JJWT does not reject tokens issued in the future; enforce it here
      // (beyond the clock-skew allowance).
      if (claims.getIssuedAt() != null
          && claims.getIssuedAt().getTime()
              > System.currentTimeMillis() + CLOCK_SKEW_SECONDS * 1000L) {
        return false;
      }
      // A correctly signed token without a subject authenticates nobody.
      String subject = claims.getSubject();
      return subject != null && !subject.isBlank();
    } catch (JwtException | IllegalArgumentException tokenValidationFailure) {
      // Signature mismatch, expired, malformed, wrong issuer/audience - all mean
      // "not authenticated".
      return false;
    }
  }

  private Mono<Void> respondForbidden(ServerWebExchange exchange) {

    ProblemDetail problem =
        GatewayProblemDetails.of(
            HttpStatus.FORBIDDEN,
            "forbidden",
            "Forbidden",
            "This path is not available through the com.platform.gateway.",
            exchange);
    return GatewayProblemDetails.write(exchange, problem, objectMapper);
  }

  /**
   * Returns the arguments type of this filter factory.
   *
   * @return the {@link Config} class
   */
  @Override
  public Class<Config> getConfigClass() {
    return Config.class;
  }

  /**
   * Per-route arguments type required by {@link GatewayFilterFactory}; this filter is
   * configurable per route but carries no properties.
   */
  public static class Config {
    // No configuration properties for this filter
  }
}
