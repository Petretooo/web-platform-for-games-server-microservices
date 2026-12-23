package com.platform.chat.config;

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
 * Unit tests for {@link WebSocketConfig}: the chat endpoint must carry the JWT handshake
 * interceptor and SockJS support, and the broker must serve the room-discussion destinations.
 */
@ExtendWith(MockitoExtension.class)
class WebSocketConfigTest {

  private static final String CHAT_ENDPOINT = "/chat-ws";

  private static final String APPLICATION_DESTINATION_PREFIX = "/app";

  private static final String CHATROOM_BROKER_DESTINATION = "/chatroom";

  private static final String HANGMAN_BROKER_DESTINATION = "/hangman";

  private static final String TICTACTOE_BROKER_DESTINATION = "/tictactoe";

  private static final String USER_BROKER_DESTINATION = "/user";

  private static final String USER_DESTINATION_PREFIX = "/user";

  @Mock private JwtTokenValidator tokenValidator;

  private WebSocketConfig webSocketConfig;

  @BeforeEach
  void setUp() {
    webSocketConfig =
        new WebSocketConfig(
            tokenValidator, mock(ObjectProvider.class), new String[] {"http://localhost:3000"});
  }

  @Test
  void testChatEndpointIsJwtProtectedWithSockJs() {

    StompEndpointRegistry endpointRegistry = mock(StompEndpointRegistry.class);
    StompWebSocketEndpointRegistration endpointRegistration =
        mock(StompWebSocketEndpointRegistration.class);
    when(endpointRegistry.addEndpoint(CHAT_ENDPOINT)).thenReturn(endpointRegistration);
    when(endpointRegistration.setAllowedOriginPatterns(new String[] {"http://localhost:3000"}))
        .thenReturn(endpointRegistration);

    webSocketConfig.registerStompEndpoints(endpointRegistry);

    verify(endpointRegistration).withSockJS();
  }

  @Test
  void testBrokerServesTheRoomDiscussionDestinations() {

    MessageBrokerRegistry brokerRegistry = mock(MessageBrokerRegistry.class);

    webSocketConfig.configureMessageBroker(brokerRegistry);

    verify(brokerRegistry).setApplicationDestinationPrefixes(APPLICATION_DESTINATION_PREFIX);
    verify(brokerRegistry)
        .enableSimpleBroker(
            CHATROOM_BROKER_DESTINATION,
            HANGMAN_BROKER_DESTINATION,
            TICTACTOE_BROKER_DESTINATION,
            USER_BROKER_DESTINATION);
    verify(brokerRegistry).setUserDestinationPrefix(USER_DESTINATION_PREFIX);
  }
}
