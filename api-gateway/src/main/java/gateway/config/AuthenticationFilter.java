package gateway.config;

import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.GatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Gateway filter enforcing JWT authentication on all API routes.
 *
 * <p>Public paths: /api/auth/** (signin / signup must stay reachable without a token)
 *
 * <p>Blocked paths: /api/v1/users/internal/** (service-to-service credentials; those calls go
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
   * Paths of the public authentication endpoints (signin, signup).
   */
  private static final String AUTH_PATH_PREFIX = "/api/auth/";

  /**
   * Paths of the internal credential endpoints that return password hashes; those calls go
   * through Eureka service names and never arrive via the gateway.
   */
  private static final String INTERNAL_USERS_PATH_PREFIX = "/api/v1/users/internal/";

  /**
   * Path of the user collection; bulk listing and admin deletion are blocked externally.
   */
  private static final String USERS_PATH = "/api/v1/users";

  /**
   * Signing key derived from the shared platform JWT secret; fixed after construction.
   */
  private final Key signingKey;

  /**
   * Constructs the filter for the shared platform JWT secret, deriving the HMAC signing key once
   * so every route's filter validates tokens with the same key.
   *
   * @param jwtSecret signing secret security-service issues tokens with; must be at least 512
   *     bits for the HS512 signatures it produces
   */
  public AuthenticationFilter(@Value("${platform.app.jwtSecret}") String jwtSecret) {

    byte[] secretBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
    this.signingKey = Keys.hmacShaKeyFor(secretBytes);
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

      boolean publicAuthPath = path.startsWith(AUTH_PATH_PREFIX);
      if (publicAuthPath) {
        return chain.filter(exchange);
      }

      boolean internalCredentialPath = path.startsWith(INTERNAL_USERS_PATH_PREFIX);
      if (internalCredentialPath) {
        return respondForbidden(response);
      }

      boolean bulkUserListing = USERS_PATH.equals(path) && HttpMethod.GET.equals(method);
      if (bulkUserListing) {
        return respondForbidden(response);
      }

      boolean userAdminDeletion = path.startsWith(USERS_PATH) && HttpMethod.DELETE.equals(method);
      if (userAdminDeletion) {
        return respondForbidden(response);
      }

      boolean authenticated = isAuthenticated(request);
      if (!authenticated) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        return response.setComplete();
      }
      return chain.filter(exchange);
    };
  }

  /**
   * Checks the request's authorization header for a bearer token with a valid signature and
   * unexpired claims; anything missing, malformed, forged or expired means not authenticated.
   *
   * @param request the incoming gateway request
   * @return true when the request carries a valid platform JWT
   */
  private boolean isAuthenticated(ServerHttpRequest request) {

    String authorizationHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    boolean headerPresent = authorizationHeader != null;
    if (!headerPresent) {
      return false;
    }

    boolean bearerHeaderPresent = authorizationHeader.startsWith(BEARER_PREFIX);
    if (!bearerHeaderPresent) {
      return false;
    }

    int bearerPrefixLength = BEARER_PREFIX.length();
    String bearerToken = authorizationHeader.substring(bearerPrefixLength);
    JwtParser tokenParser = Jwts.parserBuilder().setSigningKey(signingKey).build();
    try {
      tokenParser.parseClaimsJws(bearerToken);
      return true;
    } catch (Exception tokenValidationFailure) {
      // Signature mismatch, expired, malformed, empty - all mean "not authenticated".
      return false;
    }
  }

  /**
   * Completes the response with 403 FORBIDDEN.
   *
   * @param response the gateway response to forbid
   * @return the completion signal the gateway filter chain expects
   */
  private static Mono<Void> respondForbidden(ServerHttpResponse response) {

    response.setStatusCode(HttpStatus.FORBIDDEN);
    return response.setComplete();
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
