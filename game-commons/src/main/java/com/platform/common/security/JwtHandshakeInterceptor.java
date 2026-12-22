package com.platform.common.security;

import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Rejects unauthenticated WebSocket handshakes for the STOMP endpoints.
 *
 * <p>Browser SockJS/WebSocket clients cannot set headers on the handshake request, so the platform
 * JWT is accepted either as a {@code ?token=<jwt>} query parameter or as an {@code Authorization:
 * Bearer} header (for native clients). On success the verified username (the JWT subject) is stored
 * in the handshake attributes under {@value #SESSION_ATTRIBUTE_USERNAME}; on failure the handshake
 * is rejected with HTTP 401 and no attributes are set.
 *
 * <p>Token checking itself is delegated to {@link JwtTokenValidator}; this class only deals with
 * the handshake protocol. Registered automatically in every STOMP service by {@link
 * JwtHandshakeAutoConfiguration}.
 */
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

  /**
   * Handshake attribute under which the verified username is stored, so downstream handlers and
   * messaging can identify the connected user.
   */
  public static final String SESSION_ATTRIBUTE_USERNAME = "username";

  /**
   * Query parameter carrying the JWT for browser (SockJS) clients.
   */
  private static final String TOKEN_QUERY_PARAM = "token";

  /**
   * Scheme prefix of the Authorization header for native clients.
   */
  private static final String BEARER_PREFIX = "Bearer ";

  private static final Logger logger = LoggerFactory.getLogger(JwtHandshakeInterceptor.class);

  /**
   * Validates candidate tokens and extracts the username.
   */
  private final JwtTokenValidator tokenValidator;

  /**
   * Constructs the interceptor that guards the STOMP endpoints: every handshake is authenticated
   * against the platform JWT before the WebSocket connection is established.
   *
   * @param tokenValidator validates JWTs and extracts the username; must not be {@code null}
   * @throws IllegalArgumentException if the validator is {@code null}
   */
  public JwtHandshakeInterceptor(JwtTokenValidator tokenValidator) {

    if (tokenValidator == null) {
      throw new IllegalArgumentException("tokenValidator must not be null");
    }

    this.tokenValidator = tokenValidator;
  }

  /**
   * {@inheritDoc}
   *
   * <p>Resolves the JWT from the request, validates it, and either stores the username in {@code
   * attributes} (accept) or sets HTTP 401 (reject).
   */
  @Override
  public boolean beforeHandshake(
      ServerHttpRequest request,
      ServerHttpResponse response,
      WebSocketHandler wsHandler,
      Map<String, Object> attributes) {

    String requestToken = resolveToken(request);
    Optional<String> username = tokenValidator.validate(requestToken);

    boolean handshakeAuthenticated = username.isPresent();
    if (!handshakeAuthenticated) {
      logger.warn("Rejected WebSocket handshake: missing or invalid JWT");
      response.setStatusCode(HttpStatus.UNAUTHORIZED);
      return false;
    }

    String authenticatedUsername = username.get();
    attributes.put(SESSION_ATTRIBUTE_USERNAME, authenticatedUsername);
    return true;
  }

  /**
   * {@inheritDoc}
   *
   * <p>Session attributes are already populated by {@link #beforeHandshake}; nothing to do
   * afterwards.
   */
  @Override
  public void afterHandshake(
      ServerHttpRequest request,
      ServerHttpResponse response,
      WebSocketHandler wsHandler,
      Exception exception) {
    // nothing to do after the handshake
  }

  private String resolveToken(ServerHttpRequest request) {

    String token =
        UriComponentsBuilder.fromUri(request.getURI())
            .build()
            .getQueryParams()
            .getFirst(TOKEN_QUERY_PARAM);
    if (token != null) {
      return token;
    }

    String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
    // Guarded switch pattern: only a Bearer header carries a token.
    return switch (authHeader) {
      case null -> null;
      case String header when header.startsWith(BEARER_PREFIX) ->
          header.substring(BEARER_PREFIX.length());
      default -> null;
    };
  }
}
