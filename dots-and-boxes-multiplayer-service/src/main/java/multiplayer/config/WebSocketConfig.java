package multiplayer.config;

import org.springframework.beans.factory.annotation.Autowired;
import platform.common.security.JwtHandshakeInterceptor;
	import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

	// P1 fix: reject WebSocket handshakes without a valid platform JWT.
	@Autowired
	private JwtHandshakeInterceptor jwtHandshakeInterceptor;

	@Override
	public void registerStompEndpoints(StompEndpointRegistry registry) {
		registry.addEndpoint("/dotsandboxes-ws")
				.addInterceptors(jwtHandshakeInterceptor)
				.setAllowedOriginPatterns("*")
				.withSockJS();
	}

	@Override
	public void configureMessageBroker(MessageBrokerRegistry registry) {
		registry.setApplicationDestinationPrefixes("/app");
		registry.enableSimpleBroker("/chatroom", "/hangman", "/tictactoe", "/dotsandboxes", "/user");
		registry.setUserDestinationPrefix("/user");
	}
}
