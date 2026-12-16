package gateway.config;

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

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Gateway filter enforcing JWT authentication on all API routes.
 *
 * Public paths:  /api/auth/** (signin / signup must stay reachable without a token)
 * Blocked paths: /api/v1/users/internal/** (service-to-service credentials; those calls
 *                go through Eureka directly and never arrive via the gateway),
 *                GET /api/v1/users (bulk user listing) and DELETE /api/v1/users/** (admin ops)
 * Everything else: requires a valid "Authorization: Bearer &lt;jwt&gt;" header signed with the
 *                shared platform JWT secret (same secret security-service issues tokens with).
 */
@Component
public class AuthenticationFilter implements GatewayFilterFactory<AuthenticationFilter.Config> {

	private static final String BEARER_PREFIX = "Bearer ";

	@Value("${platform.app.jwtSecret}")
	private String jwtSecret;

	@Override
	public GatewayFilter apply(Config config) {
		Key signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));

		return (exchange, chain) -> {
			ServerHttpRequest request = exchange.getRequest();
			ServerHttpResponse response = exchange.getResponse();
			String path = request.getURI().getRawPath();

			// 1. Public authentication endpoints.
			if (path.startsWith("/api/auth/")) {
				return chain.filter(exchange);
			}

			// 2. Internal credential endpoints (return password hashes) are never
			//    reachable from outside; services call them via Eureka service names.
			if (path.startsWith("/api/v1/users/internal/")) {
				response.setStatusCode(HttpStatus.FORBIDDEN);
				return response.setComplete();
			}

			// 3. Admin operations on the user collection are blocked externally.
			if (path.equals("/api/v1/users") && HttpMethod.GET.equals(request.getMethod())) {
				response.setStatusCode(HttpStatus.FORBIDDEN);
				return response.setComplete();
			}
			if (path.startsWith("/api/v1/users") && HttpMethod.DELETE.equals(request.getMethod())) {
				response.setStatusCode(HttpStatus.FORBIDDEN);
				return response.setComplete();
			}

			// 4. Everything else requires a valid JWT.
			if (!isAuthenticated(request, signingKey)) {
				response.setStatusCode(HttpStatus.UNAUTHORIZED);
				return response.setComplete();
			}
			return chain.filter(exchange);
		};
	}

	private boolean isAuthenticated(ServerHttpRequest request, Key signingKey) {
		String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
		if (header == null || !header.startsWith(BEARER_PREFIX)) {
			return false;
		}
		try {
			Jwts.parserBuilder()
					.setSigningKey(signingKey)
					.build()
					.parseClaimsJws(header.substring(BEARER_PREFIX.length()));
			return true;
		} catch (Exception e) {
			// Signature mismatch, expired, malformed, empty - all mean "not authenticated".
			return false;
		}
	}

	@Override
	public Class<Config> getConfigClass() {
		return Config.class;
	}

	public static class Config {
		// No configuration properties for this filter
	}
}