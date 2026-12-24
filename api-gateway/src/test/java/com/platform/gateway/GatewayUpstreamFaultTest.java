package com.platform.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.platform.gateway.config.AuthenticationFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Upstream fault-injection tests (QA-05) for the gateway: a test-only route points the real
 * {@link AuthenticationFilter} and routing pipeline straight at a WireMock upstream, so delayed,
 * missing and erroring downstream responses can be stubbed without Eureka. The tests pin that
 * upstream statuses pass through, a slow upstream fails fast as 504, and a failed mutation is
 * never retried.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      GatewayTestSettings.EUREKA_DISABLED_PROPERTY,
      // SEC-05: no committed secret default remains; tests inject their own.
      "platform.app.jwtSecret=unit-test-jwt-signing-secret-well-over-the-64-byte-minimum-for-hs512",
      // The test route table replaces GatewayConfig's bean by name.
      "spring.main.allow-bean-definition-overriding=true"
    })
class GatewayUpstreamFaultTest {

  private static final String TEST_JWT_SECRET =
      "unit-test-jwt-signing-secret-well-over-the-64-byte-minimum-for-hs512";

  private static final String ROOMS_PATH = "/api/v1/tictactoe/rooms";

  private static final WireMockServer WIREMOCK =
      new WireMockServer(WireMockConfiguration.options().dynamicPort());

  static {
    WIREMOCK.start();
    com.github.tomakehurst.wiremock.client.WireMock.configureFor("localhost", WIREMOCK.port());
  }

  @DynamicPropertySource
  static void wireMockProperties(DynamicPropertyRegistry registry) {

    registry.add("wiremock.port", WIREMOCK::port);
  }

  @AfterAll
  static void stopWireMock() {

    WIREMOCK.stop();
  }

  @BeforeEach
  void resetWireMock() {

    WIREMOCK.resetAll();
  }

  @LocalServerPort private int port;

  @Test
  void upstreamSuccessPassesThrough() throws IOException, InterruptedException {

    stubFor(
        get(urlPathEqualTo(ROOMS_PATH))
            .willReturn(
                aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"rooms\":[]}")));

    HttpResponse<String> response = send(ROOMS_PATH, HttpRequest.newBuilder().GET());

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).contains("\"rooms\"");
    verify(1, getRequestedFor(urlPathEqualTo(ROOMS_PATH)));
  }

  @Test
  void upstreamNotFoundPassesThrough() throws IOException, InterruptedException {

    stubFor(
        get(urlPathEqualTo(ROOMS_PATH + "/missing"))
            .willReturn(aResponse().withStatus(404).withBody("{\"detail\":\"no such room\"}")));

    HttpResponse<String> response = send(ROOMS_PATH + "/missing", HttpRequest.newBuilder().GET());

    assertThat(response.statusCode()).isEqualTo(404);
    verify(1, getRequestedFor(urlPathEqualTo(ROOMS_PATH + "/missing")));
  }

  @Test
  void upstreamServerErrorPassesThrough() throws IOException, InterruptedException {

    stubFor(
        get(urlPathEqualTo(ROOMS_PATH))
            .willReturn(aResponse().withStatus(503).withBody("{\"detail\":\"down\"}")));

    HttpResponse<String> response = send(ROOMS_PATH, HttpRequest.newBuilder().GET());

    assertThat(response.statusCode()).isEqualTo(503);
    verify(1, getRequestedFor(urlPathEqualTo(ROOMS_PATH)));
  }

  @Test
  void delayedUpstreamFailsFastAsGatewayTimeout() throws IOException, InterruptedException {

    stubFor(
        get(urlPathEqualTo(ROOMS_PATH))
            .willReturn(aResponse().withStatus(200).withFixedDelay(2000)));

    HttpResponse<String> response = send(ROOMS_PATH, HttpRequest.newBuilder().GET());

    assertThat(response.statusCode()).isEqualTo(504);
    assertThat(response.headers().firstValue("Content-Type")).contains("application/problem+json");
    assertThat(response.body()).contains("unavailable");
  }

  @Test
  void failedMutationIsNotRetried() throws IOException, InterruptedException {

    stubFor(
        post(urlPathEqualTo(ROOMS_PATH))
            .willReturn(aResponse().withStatus(500).withBody("{\"detail\":\"boom\"}")));

    HttpResponse<String> response =
        send(
            ROOMS_PATH,
            HttpRequest.newBuilder()
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"room\"}")));

    assertThat(response.statusCode()).isEqualTo(500);
    verify(1, postRequestedFor(urlPathEqualTo(ROOMS_PATH)));
  }

  private HttpResponse<String> send(String path, HttpRequest.Builder builder)
      throws IOException, InterruptedException {

    builder
        .uri(URI.create("http://localhost:" + port + path))
        .header("Authorization", "Bearer " + validToken())
        .header("Content-Type", "application/json");
    return HttpClient.newHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
  }

  private static String validToken() {

    SecretKey signingKey = Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
    return Jwts.builder()
        .subject("alice")
        .issuer("web-platform-for-games")
        .claim("aud", "web-platform-for-games-api")
        .expiration(new Date(System.currentTimeMillis() + Duration.ofHours(1).toMillis()))
        .signWith(signingKey, Jwts.SIG.HS512)
        .compact();
  }

  /**
   * Test-only route table: the production {@code lb://} routes need Eureka, so this primary
   * locator routes the tictactoe path straight at WireMock behind the real authentication
   * filter.
   */
  @TestConfiguration
  static class WireMockRouteConfig {

    @Bean("customRouteLocator")
    RouteLocator wireMockRouteLocator(
        RouteLocatorBuilder builder,
        AuthenticationFilter authenticationFilter,
        @Value("${wiremock.port}") int wireMockPort) {

      return builder
          .routes()
          .route(
              "wiremock-tictactoe",
              r ->
                  r.path(ROOMS_PATH, ROOMS_PATH + "/**")
                      .filters(f ->
                          f.filter(authenticationFilter.apply(new AuthenticationFilter.Config())))
                      // Controlled upstream timeout for the delayed-response case.
                      .metadata("response-timeout", 200)
                      .uri("http://localhost:" + wireMockPort))
          .build();
    }
  }
}
