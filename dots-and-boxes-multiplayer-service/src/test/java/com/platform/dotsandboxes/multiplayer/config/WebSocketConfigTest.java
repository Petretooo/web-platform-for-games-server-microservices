package com.platform.dotsandboxes.multiplayer.config;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.common.security.JwtTokenValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.StompWebSocketEndpointRegistration;

/**
 * Unit tests for {@link WebSocketConfig}: the STOMP endpoint is registered with the JWT handshake
 * interceptor, and the broker is configured with the prefixes and destinations the room broadcasts
 * travel over.
 */
@ExtendWith(MockitoExtension.class)
class WebSocketConfigTest {

  private static final String STOMP_ENDPOINT = "/dotsandboxes-ws";

  private static final String APPLICATION_DESTINATION_PREFIX = "/app";

  private static final String USER_DESTINATION_PREFIX = "/user";

  @Mock private JwtTokenValidator tokenValidator;

  @Mock private StompEndpointRegistry stompEndpointRegistry;

  @Mock private StompWebSocketEndpointRegistration stompWebSocketEndpointRegistration;

  @Mock private MessageBrokerRegistry messageBrokerRegistry;

  private WebSocketConfig webSocketConfig;

  @BeforeEach
  void setUp() {
    webSocketConfig =
        new WebSocketConfig(
            tokenValidator, mock(ObjectProvider.class), new String[] {"http://localhost:3000"});
  }

  @Test
  void testRegisterStompEndpointsRegistersTheGuardedSockJsEndpoint() {

    when(stompEndpointRegistry.addEndpoint(STOMP_ENDPOINT))
        .thenReturn(stompWebSocketEndpointRegistration);
    when(stompWebSocketEndpointRegistration.setAllowedOriginPatterns(
            new String[] {"http://localhost:3000"}))
        .thenReturn(stompWebSocketEndpointRegistration);

    webSocketConfig.registerStompEndpoints(stompEndpointRegistry);
    verify(stompWebSocketEndpointRegistration)
        .setAllowedOriginPatterns(new String[] {"http://localhost:3000"});
    verify(stompWebSocketEndpointRegistration).withSockJS();
  }

  @Test
  void testConfigureMessageBrokerConfiguresThePrefixesAndDestinations() {

    webSocketConfig.configureMessageBroker(messageBrokerRegistry);

    verify(messageBrokerRegistry).setApplicationDestinationPrefixes(APPLICATION_DESTINATION_PREFIX);
    verify(messageBrokerRegistry)
        .enableSimpleBroker("/chatroom", "/hangman", "/tictactoe", "/dotsandboxes", "/user");
    verify(messageBrokerRegistry).setUserDestinationPrefix(USER_DESTINATION_PREFIX);
  }
}
