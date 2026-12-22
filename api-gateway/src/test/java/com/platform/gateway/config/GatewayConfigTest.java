package com.platform.gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.gateway.GatewayTestSettings;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;

/**
 * Tests for {@link GatewayConfig}: the route table must declare every platform route with the
 * right destination, and the REST routes must carry the authentication filter while the
 * WebSocket routes must not. The configuration is exercised through the booted application
 * context, so the assertions run against the real beans the gateway serves its routes from.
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
   * Route id of the tictactoe REST service.
   */
  private static final String TICTACTOE_ROUTE_ID = "tictactoe-service";

  /**
   * Expected load-balanced destination of the tictactoe route.
   */
  private static final URI TICTACTOE_ROUTE_URI = URI.create("lb://tictactoe-service");

  /**
   * Route id of the tictactoe multiplayer WebSocket route.
   */
  private static final String TICTACTOE_WS_ROUTE_ID = "tictactoe-service-multiplayer";

  /**
   * Expected load-balanced destination of the tictactoe WebSocket route.
   */
  private static final URI TICTACTOE_WS_ROUTE_URI =
      URI.create("lb://tictactoe-multiplayer-service");

  /**
   * Number of routes the platform route table declares.
   */
  private static final int EXPECTED_ROUTE_COUNT = 10;

  @Autowired private GatewayConfig gatewayConfig;

  @Autowired private RouteLocatorBuilder routeLocatorBuilder;

  @Test
  void testRouteTableDeclaresEveryPlatformRoute() {

    List<Route> routes = platformRoutes();

    int routeCount = routes.size();
    assertThat(routeCount).isEqualTo(EXPECTED_ROUTE_COUNT);
  }

  @Test
  void testRestRouteIsLoadBalancedAndAuthenticated() {

    List<Route> routes = platformRoutes();
    Route tictactoeRoute = routeWithId(routes, TICTACTOE_ROUTE_ID);

    URI routeUri = tictactoeRoute.getUri();
    assertThat(routeUri).isEqualTo(TICTACTOE_ROUTE_URI);

    List<GatewayFilter> routeFilters = tictactoeRoute.getFilters();
    boolean authenticationFilterApplied = !routeFilters.isEmpty();
    assertThat(authenticationFilterApplied).isTrue();
  }

  @Test
  void testWebSocketRouteIsDirectAndUnfiltered() {

    List<Route> routes = platformRoutes();
    Route wsRoute = routeWithId(routes, TICTACTOE_WS_ROUTE_ID);

    URI routeUri = wsRoute.getUri();
    assertThat(routeUri).isEqualTo(TICTACTOE_WS_ROUTE_URI);

    List<GatewayFilter> routeFilters = wsRoute.getFilters();
    boolean authenticationFilterApplied = !routeFilters.isEmpty();
    assertThat(authenticationFilterApplied).isFalse();
  }

  private List<Route> platformRoutes() {

    RouteLocator routeLocator = gatewayConfig.customRouteLocator(routeLocatorBuilder);
    List<Route> routes = routeLocator.getRoutes().collectList().block();
    return routes;
  }

  private static Route routeWithId(List<Route> routes, String routeId) {

    Route route =
        routes.stream()
            .filter(candidate -> routeId.equals(candidate.getId()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No route with id: " + routeId));
    return route;
  }
}
