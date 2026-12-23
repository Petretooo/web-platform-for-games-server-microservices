package com.platform.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.gateway.GatewayTestSettings;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.config.GlobalCorsProperties;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.web.cors.CorsConfiguration;

/**
 * Tests for {@link GatewayConfig}: the route table must declare every platform route with the
 * right load-balanced destination and path predicate, REST routes must carry the authentication
 * filter while WebSocket routes must not, and no two routes may claim the same id. The
 * configuration is exercised through the booted application context, so the assertions run
 * against the real beans the gateway serves its routes from.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      GatewayTestSettings.EUREKA_DISABLED_PROPERTY,
      // SEC-05: no committed secret default remains; tests inject their own.
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
public class GatewayConfigTest {

  /**
   * Expected route table: route id → load-balanced destination URI. Every REST route is JWT
   * enforced; every WebSocket route is unfiltered (browsers cannot set Authorization headers on
   * SockJS handshakes).
   */
  private static final Map<String, URI> EXPECTED_ROUTES =
      Map.ofEntries(
          Map.entry("tictactoe-service", URI.create("lb://tictactoe-service")),
          Map.entry("hangman-service", URI.create("lb://hangman-service")),
          Map.entry("user-service", URI.create("lb://user-service")),
          Map.entry("security-service", URI.create("lb://security-service")),
          Map.entry("data-aggregation-service", URI.create("lb://data-aggregation-service")),
          Map.entry("dots-and-boxes-service", URI.create("lb://dots-and-boxes-service")),
          Map.entry(
              "tictactoe-service-multiplayer", URI.create("lb://tictactoe-multiplayer-service")),
          Map.entry("hangman-service-multiplayer", URI.create("lb://hangman-multiplayer-service")),
          Map.entry("chat-service", URI.create("lb://chat-service")),
          Map.entry(
              "dots-and-boxes-service-multiplayer",
              URI.create("lb://dots-and-boxes-multiplayer-service")));

  /**
   * Expected path predicates per route id. The WebSocket paths must match the SockJS endpoint
   * constants of the owning services (and the frontend's {@code wsPathFor} derivation).
   */
  private static final Map<String, List<String>> EXPECTED_PATHS =
      Map.ofEntries(
          Map.entry("tictactoe-service", List.of("/api/v1/tictactoe/**")),
          Map.entry("hangman-service", List.of("/api/v1/hangman/**")),
          Map.entry("user-service", List.of("/api/v1/users/**", "/api/v1/internal/**")),
          Map.entry("security-service", List.of("/api/v1/auth/**")),
          Map.entry("data-aggregation-service", List.of("/api/v1/statistics/**")),
          Map.entry("dots-and-boxes-service", List.of("/api/v1/dots-and-boxes/**")),
          Map.entry("tictactoe-service-multiplayer", List.of("/tictactoe-ws/**")),
          Map.entry("hangman-service-multiplayer", List.of("/hangman-ws/**")),
          Map.entry("chat-service", List.of("/chat-ws/**")),
          Map.entry("dots-and-boxes-service-multiplayer", List.of("/dotsandboxes-ws/**")));

  /**
   * Route ids whose routes are WebSocket routes and therefore unfiltered.
   */
  private static final List<String> WEBSOCKET_ROUTE_IDS =
      List.of(
          "tictactoe-service-multiplayer",
          "hangman-service-multiplayer",
          "chat-service",
          "dots-and-boxes-service-multiplayer");

  @Autowired private GatewayConfig gatewayConfig;

  @Autowired private RouteLocatorBuilder routeLocatorBuilder;

  @Autowired private GlobalCorsProperties corsProperties;

  @Test
  void testGlobalCorsRestrictsOriginsAndDisallowsCredentials() {

    // SEC-10: explicit origins only (no wildcard), stateless Bearer auth.
    assertThat(corsProperties.getCorsConfigurations()).hasSize(1);
    CorsConfiguration config =
        corsProperties.getCorsConfigurations().values().stream().findFirst().orElseThrow();
    assertThat(config).isNotNull();
    assertThat(config.getAllowedOrigins()).containsExactly("http://localhost:3000");
    assertThat(config.getAllowedOrigins()).doesNotContain("*");
    assertThat(config.getAllowedMethods()).containsExactly("GET", "POST", "DELETE", "OPTIONS");
    assertThat(config.getAllowedHeaders()).containsExactly("Authorization", "Content-Type");
    assertThat(config.getAllowCredentials()).isFalse();
    assertThat(config.getMaxAge()).isEqualTo(3600L);
  }

  @Test
  void testRouteTableDeclaresEveryPlatformRouteExactlyOnce() {

    List<Route> routes = platformRoutes();

    assertThat(routes).hasSize(EXPECTED_ROUTES.size());
    assertThat(routes.stream().map(Route::getId).toList())
        .containsExactlyInAnyOrderElementsOf(EXPECTED_ROUTES.keySet());
  }

  @Test
  void testEveryRouteIsLoadBalancedToItsEurekaServiceName() {

    for (Route route : platformRoutes()) {
      URI expectedUri = EXPECTED_ROUTES.get(route.getId());
      assertThat(route.getUri()).as("destination of %s", route.getId()).isEqualTo(expectedUri);
      assertThat(route.getUri().getScheme()).as("scheme of %s", route.getId()).isEqualTo("lb");
    }
  }

  @Test
  void testEveryRouteClaimsItsExpectedPathPredicates() {

    for (Route route : platformRoutes()) {
      String predicate = route.getPredicate().toString();
      for (String expectedPath : EXPECTED_PATHS.get(route.getId())) {
        assertThat(predicate).as("predicate of %s", route.getId()).contains(expectedPath);
      }
    }
  }

  @Test
  void testRestRoutesAreAuthenticatedAndWebSocketRoutesAreUnfiltered() {

    for (Route route : platformRoutes()) {
      List<GatewayFilter> filters = route.getFilters();
      if (WEBSOCKET_ROUTE_IDS.contains(route.getId())) {
        assertThat(filters).as("filters of WebSocket route %s", route.getId()).isEmpty();
      } else {
        assertThat(filters).as("filters of REST route %s", route.getId()).isNotEmpty();
      }
    }
  }

  private List<Route> platformRoutes() {

    RouteLocator routeLocator = gatewayConfig.customRouteLocator(routeLocatorBuilder);
    return routeLocator.getRoutes().collectList().block();
  }
}
