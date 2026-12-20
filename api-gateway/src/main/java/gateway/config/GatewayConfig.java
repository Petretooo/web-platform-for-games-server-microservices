package gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the platform route table: REST routes under /api/** are JWT-enforced by {@link
 * AuthenticationFilter} and routed to the owning service, while WebSocket routes give each
 * multiplayer service its own SockJS/STOMP endpoint path and pass through unfiltered.
 */
@Configuration
public class GatewayConfig {

  private final AuthenticationFilter authenticationFilter;

  /**
   * Constructs the route configuration with the authentication filter every REST route applies.
   *
   * @param authenticationFilter the JWT filter applied to all REST routes
   */
  public GatewayConfig(AuthenticationFilter authenticationFilter) {
    this.authenticationFilter = authenticationFilter;
  }

  /**
   * Builds the platform route table.
   *
   * <p>REST routes: JWT enforced by {@link AuthenticationFilter}, routed to the owning service
   * by Eureka service name. WebSocket routes: each service gets its own SockJS/STOMP endpoint
   * path (previously all four shared the same generic predicates - /websocket/**, /sockjs/**,
   * /info/**, /ws/** - so only the first-declared route could ever match). No JWT filter on
   * WebSocket routes: browsers cannot set Authorization headers on WebSocket/SockJS handshakes;
   * WS-level auth is a separate later phase.
   *
   * @param builder the route locator builder supplied by Spring Cloud Gateway
   * @return the locator exposing every platform route
   */
  @Bean
  public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {

    AuthenticationFilter.Config authConfig = new AuthenticationFilter.Config();
    return builder
        .routes()
        // --- REST routes: JWT enforced by AuthenticationFilter ---
        .route(
            "tictactoe-service",
            r ->
                r.path("/api/v1/games/tictactoe/**", "/api/v1/multiplayer/tictactoe/**")
                    .filters(f -> f.filter(authenticationFilter.apply(authConfig)))
                    .uri("lb://tictactoe-service"))
        .route(
            "hangman-service",
            r ->
                r.path(
                        "/api/v1/games/hangman/**",
                        "/api/v1/game/stats/**",
                        "/api/v1/alphabet/**",
                        "/api/v1/rank/**",
                        "/api/v1/words/**",
                        "/api/v1/multiplayer/hangman/**")
                    .filters(f -> f.filter(authenticationFilter.apply(authConfig)))
                    .uri("lb://hangman-service"))
        .route(
            "user-service",
            r ->
                r.path("/api/v1/users/**")
                    .filters(f -> f.filter(authenticationFilter.apply(authConfig)))
                    .uri("lb://user-service"))
        .route(
            "security-service",
            r ->
                r.path("/api/auth/**")
                    .filters(f -> f.filter(authenticationFilter.apply(authConfig)))
                    .uri("lb://security-service"))
        .route(
            "data-aggregation-service",
            r ->
                r.path("/api/v1/stats/**")
                    .filters(f -> f.filter(authenticationFilter.apply(authConfig)))
                    .uri("lb://data-aggregation-service"))
        .route(
            "dots-and-boxes-service",
            r ->
                r.path("/api/v1/games/dotsandboxes/**", "/api/v1/multiplayer/dotsandboxes/**")
                    .filters(f -> f.filter(authenticationFilter.apply(authConfig)))
                    .uri("lb://dots-and-boxes-service"))
        // --- WebSocket routes: one SockJS/STOMP endpoint path per service, unfiltered ---
        .route(
            "tictactoe-service-multiplayer",
            r -> r.path("/tictactoe-ws/**").uri("lb://tictactoe-multiplayer-service"))
        .route(
            "hangman-service-multiplayer",
            r -> r.path("/hangman-ws/**").uri("lb://hangman-multiplayer-service"))
        .route("chat-service", r -> r.path("/chat-ws/**").uri("lb://chat-service"))
        .route(
            "dots-and-boxes-service-multiplayer",
            r -> r.path("/dotsandboxes-ws/**").uri("lb://dots-and-boxes-multiplayer-service"))
        .build();
  }
}
