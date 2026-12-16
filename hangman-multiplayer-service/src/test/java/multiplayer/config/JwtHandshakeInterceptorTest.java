package multiplayer.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

/**
 * P1: WebSocket handshake auth tests. The interceptor must accept a valid
 * ?token= JWT (or Authorization: Bearer header) and reject everything else.
 */
public class JwtHandshakeInterceptorTest {

	private static final String SECRET = "n4VTUMtDkF8yz4VWAvUaN31PDls8nrm0MbtmxAIBaA2MZWE3h2BtYpNnMuebUv8Agxs0q0ga5IE1JKNZvfeuZA";

	private JwtHandshakeInterceptor interceptor;

	@BeforeEach
	void setUp() {
		interceptor = new JwtHandshakeInterceptor();
		ReflectionTestUtils.setField(interceptor, "jwtSecret", SECRET);
	}

	private String token(String subject, long ttlMillis) {
		return Jwts.builder()
				.setSubject(subject)
				.setIssuedAt(new Date())
				.setExpiration(new Date(System.currentTimeMillis() + ttlMillis))
				.signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS512)
				.compact();
	}

	private ServerHttpRequest request(String url) {
		ServerHttpRequest request = mock(ServerHttpRequest.class);
		when(request.getURI()).thenReturn(URI.create(url));
		when(request.getHeaders()).thenReturn(new HttpHeaders());
		return request;
	}

	@Test
	void testValidTokenQueryParameterAccepted() {

		ServerHttpRequest request = request(
				"http://localhost/tictactoe-ws?token=" + token("alice", 3600_000));
		ServerHttpResponse response = mock(ServerHttpResponse.class);
		Map<String, Object> attributes = new HashMap<>();

		boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

		assertTrue(accepted);
		assertEquals("alice", attributes.get("username"));
	}

	@Test
	void testAuthorizationHeaderBearerAccepted() {

		ServerHttpRequest request = mock(ServerHttpRequest.class);
		when(request.getURI()).thenReturn(URI.create("http://localhost/tictactoe-ws"));
		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + token("bob", 3600_000));
		when(request.getHeaders()).thenReturn(headers);

		ServerHttpResponse response = mock(ServerHttpResponse.class);
		Map<String, Object> attributes = new HashMap<>();

		boolean accepted = interceptor.beforeHandshake(request, response, null, attributes);

		assertTrue(accepted);
		assertEquals("bob", attributes.get("username"));
	}

	@Test
	void testMissingTokenRejected() {

		ServerHttpRequest request = request("http://localhost/tictactoe-ws");
		ServerHttpResponse response = mock(ServerHttpResponse.class);

		boolean accepted = interceptor.beforeHandshake(request, response, null, new HashMap<>());

		assertFalse(accepted);
		verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void testExpiredTokenRejected() {

		ServerHttpRequest request = request(
				"http://localhost/tictactoe-ws?token=" + token("alice", -3600_000));
		ServerHttpResponse response = mock(ServerHttpResponse.class);

		boolean accepted = interceptor.beforeHandshake(request, response, null, new HashMap<>());

		assertFalse(accepted);
		verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void testTokenSignedWithDifferentSecretRejected() {

		String otherSecret = "anotherSecretThatIsAlsoLongEnoughForHs512SigningAlgorithmRequirements123456";
		String foreignToken = Jwts.builder()
				.setSubject("mallory")
				.setExpiration(new Date(System.currentTimeMillis() + 3600_000))
				.signWith(Keys.hmacShaKeyFor(otherSecret.getBytes(StandardCharsets.UTF_8)),
						SignatureAlgorithm.HS512)
				.compact();

		ServerHttpRequest request = request("http://localhost/tictactoe-ws?token=" + foreignToken);
		ServerHttpResponse response = mock(ServerHttpResponse.class);

		boolean accepted = interceptor.beforeHandshake(request, response, null, new HashMap<>());

		assertFalse(accepted);
		verify(response).setStatusCode(HttpStatus.UNAUTHORIZED);
	}

	@Test
	void testValidateAndGetUsernameNullAndBlank() {
		assertNull(interceptor.validateAndGetUsername(null));
		assertNull(interceptor.validateAndGetUsername(""));
		assertNull(interceptor.validateAndGetUsername("   "));
	}
}