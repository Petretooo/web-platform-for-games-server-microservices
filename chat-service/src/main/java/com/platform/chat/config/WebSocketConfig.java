package com.platform.chat.config;

import com.platform.common.security.JwtTokenValidator;
import com.platform.common.security.RoomMembershipChecker;
import com.platform.common.security.StompChannelInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP-over-WebSocket configuration of the chat service: registers the authenticated chat
 * endpoint and the broker destinations the room discussions are broadcast on.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

  /**
   * STOMP endpoint clients open their WebSocket connection on.
   */
  static final String CHAT_ENDPOINT = "/chat-ws";

  /**
   * Prefix of the destinations clients send chat messages to.
   */
  static final String APPLICATION_DESTINATION_PREFIX = "/app";

  /**
   * Destinations the simple broker delivers room discussions and user messages on.
   */
  static final String[] SIMPLE_BROKER_DESTINATIONS = {
    "/chatroom", "/hangman", "/tictactoe", "/user"
  };

  /**
   * Prefix of the destinations addressed to a single user.
   */
  static final String USER_DESTINATION_PREFIX = "/user";

  private final JwtTokenValidator tokenValidator;

  private final ObjectProvider<RoomMembershipChecker> membershipCheckerProvider;

  /**
   * Browser origins allowed to open this endpoint (SEC-10), from
   * {@code platform.app.allowed-origins}; never a wildcard.
   */
  private final String[] allowedOrigins;

  /**
   * Constructs the WebSocket configuration over the shared JWT validator.
   *
   * @param tokenValidator validates the Bearer token on STOMP CONNECT frames
   * @param membershipCheckerProvider the room membership checker, when the service has one
   */
  // The origins arrive as a @Value-injected array; varargs would change the
  // injection contract (CI-04 PMD suppression).
  @SuppressWarnings("PMD.UseVarargs")
  public WebSocketConfig(
      JwtTokenValidator tokenValidator,
      ObjectProvider<RoomMembershipChecker> membershipCheckerProvider,
      @Value("${platform.app.allowed-origins:http://localhost:3000}") String[] allowedOrigins) {
    this.tokenValidator = tokenValidator;
    // Defensive copy: the injected array must not be mutable by the caller.
    this.allowedOrigins = allowedOrigins == null ? new String[0] : allowedOrigins.clone();
    this.membershipCheckerProvider = membershipCheckerProvider;
  }

  /**
   * {@inheritDoc}
   *
   * <p>The chat endpoint carries the JWT handshake interceptor and SockJS support for browser
   * clients that cannot open a raw WebSocket.
   */
  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {

    registry.addEndpoint(CHAT_ENDPOINT).setAllowedOriginPatterns(allowedOrigins).withSockJS();
  }

  /**
   * {@inheritDoc}
   *
   * <p>Clients send to the application prefix; the simple broker serves the room discussions
   * (and the other services' topics registered on the same broker) plus per-user destinations.
   */
  @Override
  public void configureMessageBroker(MessageBrokerRegistry registry) {

    registry.setApplicationDestinationPrefixes(APPLICATION_DESTINATION_PREFIX);
    registry.enableSimpleBroker(SIMPLE_BROKER_DESTINATIONS);
    registry.setUserDestinationPrefix(USER_DESTINATION_PREFIX);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(
        new StompChannelInterceptor(
            SIMPLE_BROKER_DESTINATIONS,
            membershipCheckerProvider.getIfAvailable(),
            tokenValidator));
  }
}
