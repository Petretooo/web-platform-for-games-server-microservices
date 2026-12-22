package com.platform.dotsandboxes.multiplayer.config;

import com.platform.common.security.JwtHandshakeInterceptor;
import com.platform.common.security.RoomMembershipChecker;
import com.platform.common.security.StompChannelInterceptor;
import org.springframework.beans.factory.ObjectProvider;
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

  /**
   * The interceptor rejecting handshakes without a valid platform JWT.
   */
  private final JwtHandshakeInterceptor jwtHandshakeInterceptor;

  private final ObjectProvider<RoomMembershipChecker> membershipCheckerProvider;

  /**
   * Constructs the WebSocket configuration over the shared JWT handshake interceptor.
   *
   * @param jwtHandshakeInterceptor the interceptor rejecting unauthenticated handshakes
   */
  public WebSocketConfig(
      JwtHandshakeInterceptor jwtHandshakeInterceptor,
      ObjectProvider<RoomMembershipChecker> membershipCheckerProvider) {
    this.jwtHandshakeInterceptor = jwtHandshakeInterceptor;
    this.membershipCheckerProvider = membershipCheckerProvider;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {

    registry
        .addEndpoint(STOMP_ENDPOINT)
        .addInterceptors(jwtHandshakeInterceptor)
        .setAllowedOriginPatterns("*")
        .withSockJS();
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
            BROKER_DESTINATIONS, membershipCheckerProvider.getIfAvailable()));
  }
}
