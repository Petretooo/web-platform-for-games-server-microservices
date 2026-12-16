package gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

	private final AuthenticationFilter authenticationFilter;

	public GatewayConfig(AuthenticationFilter authenticationFilter) {
		this.authenticationFilter = authenticationFilter;
	}

	@Bean
	public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
		AuthenticationFilter.Config authConfig = new AuthenticationFilter.Config();
		return builder.routes()
				// --- REST routes: JWT enforced by AuthenticationFilter ---
				.route("tictactoe-service", r -> r.path("/api/v1/games/tictactoe/**", "/api/v1/multiplayer/tictactoe/**")
						.filters(f -> f.filter(authenticationFilter.apply(authConfig)))
						.uri("lb://tictactoe-service"))
				.route("hangman-service", r -> r.path("/api/v1/games/hangman/**", "/api/v1/game/stats/**", "/api/v1/alphabet/**", "/api/v1/rank/**", "/api/v1/words/**", "/api/v1/multiplayer/hangman/**")
						.filters(f -> f.filter(authenticationFilter.apply(authConfig)))
						.uri("lb://hangman-service"))
				.route("user-service", r -> r.path("/api/v1/users/**")
						.filters(f -> f.filter(authenticationFilter.apply(authConfig)))
						.uri("lb://user-service"))
				.route("security-service", r -> r.path("/api/auth/**")
						.filters(f -> f.filter(authenticationFilter.apply(authConfig)))
						.uri("lb://security-service"))
				.route("data-aggregation-service", r -> r.path("/api/v1/stats/**")
						.filters(f -> f.filter(authenticationFilter.apply(authConfig)))
						.uri("http://localhost:8088"))
				.route("dots-and-boxes-service", r -> r.path("/api/v1/games/dotsandboxes/**", "/api/v1/multiplayer/dotsandboxes/**")
						.filters(f -> f.filter(authenticationFilter.apply(authConfig)))
						.uri("lb://dots-and-boxes-service"))
				// --- WebSocket routes: each service gets its OWN SockJS/STOMP endpoint path.
				//     Previously all four shared the same generic predicates (/websocket/**,
				//     /sockjs/**, /info/**, /ws/**) so only the first-declared route could ever
				//     match. No JWT filter here: browsers cannot set Authorization headers on
				//     WebSocket/SockJS handshakes; WS-level auth is a separate later phase. ---
				.route("tictactoe-service-multiplayer", r -> r.path("/tictactoe-ws/**")
						.uri("http://localhost:8086"))
				.route("hangman-service-multiplayer", r -> r.path("/hangman-ws/**")
						.uri("http://localhost:8087"))
				.route("chat-service", r -> r.path("/chat-ws/**")
						.uri("http://localhost:8084"))
				.route("dots-and-boxes-service-multiplayer", r -> r.path("/dotsandboxes-ws/**")
						.uri("http://localhost:8090"))
				.build();
	}
}