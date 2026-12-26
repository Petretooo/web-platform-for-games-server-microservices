package com.platform.dotsandboxes.multiplayer.config;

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
 * The STOMP wiring of the service: game clients connect over the JWT-guarded {@code
 * /dotsandboxes-ws} endpoint, send messages under the {@code /app} prefix and receive room
 * broadcasts from the simple broker.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

  /**
   * The STOMP endpoint game clients connect to.
   */
  static final String STOMP_ENDPOINT = "/dotsandboxes-ws";

  /**
   * The prefix of destinations clients send messages to.
   */
  static final String APPLICATION_DESTINATION_PREFIX = "/app";

  /**
   * The broker destinations serving the room broadcasts. Wire contract: must not change.
   */
  static final String[] BROKER_DESTINATIONS = {
    "/chatroom", "/hangman", "/tictactoe", "/dotsandboxes", "/user"
  };

  /**
   * The prefix of user-specific destinations.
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
   */
  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {

    registry.addEndpoint(STOMP_ENDPOINT).setAllowedOriginPatterns(allowedOrigins).withSockJS();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void configureMessageBroker(MessageBrokerRegistry registry) {

    registry.setApplicationDestinationPrefixes(APPLICATION_DESTINATION_PREFIX);
    registry.enableSimpleBroker(BROKER_DESTINATIONS);
    registry.setUserDestinationPrefix(USER_DESTINATION_PREFIX);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(
        new StompChannelInterceptor(
            BROKER_DESTINATIONS, membershipCheckerProvider.getIfAvailable(), tokenValidator));
  }
}
