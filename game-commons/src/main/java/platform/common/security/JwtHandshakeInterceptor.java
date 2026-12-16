package platform.common.security;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * P1 fix: WebSocket handshake authentication (shared by all four STOMP
 * services via game-commons).
 *
 * Browser SockJS/WebSocket clients cannot set headers on the handshake request,
 * so the JWT is passed as a ?token=<jwt> query parameter (an Authorization:
 * Bearer header is also accepted for native clients). The token must be signed
 * with the same platform secret as api-gateway / security-service; otherwise
 * the handshake is rejected with 401 and the verified username (JWT subject)
 * is stored in the session attributes as "username".
 *
 * P2: extracted from four copy-pasted per-service copies into this shared
 * module; registered as a bean by {@link JwtHandshakeAutoConfiguration}.
 */
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

	private static final Logger logger = LoggerFactory.getLogger(JwtHandshakeInterceptor.class);

	private final String jwtSecret;

	public JwtHandshakeInterceptor(String jwtSecret) {
		this.jwtSecret = jwtSecret;
	}

	@Override
	public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
			WebSocketHandler wsHandler, Map<String, Object> attributes) {

		String username = validateAndGetUsername(extractToken(request));

		if (username == null) {
			logger.warn("Rejected WebSocket handshake: missing or invalid JWT");
			response.setStatusCode(HttpStatus.UNAUTHORIZED);
			return false;
		}

		attributes.put("username", username);
		return true;
	}

	@Override
	public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
			WebSocketHandler wsHandler, Exception exception) {
		// nothing to do after the handshake
	}

	/**
	 * Returns the JWT subject (username) when the token is present, correctly
	 * signed and not expired; null otherwise.
	 */
	public String validateAndGetUsername(String token) {

		if (token == null || token.isBlank()) {
			return null;
		}

		try {
			return Jwts.parserBuilder()
					.setSigningKey(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
					.build()
					.parseClaimsJws(token)
					.getBody()
					.getSubject();
		} catch (Exception e) {
			// expired, bad signature, malformed - all mean "not authenticated"
			return null;
		}
	}

	private String extractToken(ServerHttpRequest request) {

		String token = UriComponentsBuilder.fromUri(request.getURI())
				.build()
				.getQueryParams()
				.getFirst("token");

		if (token == null) {
			String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
			if (header != null && header.startsWith("Bearer ")) {
				token = header.substring("Bearer ".length());
			}
		}

		return token;
	}
}