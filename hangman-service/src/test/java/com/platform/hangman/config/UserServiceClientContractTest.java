package com.platform.hangman.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.common.api.ApiProblemDetails;
import com.platform.common.api.RequestIdFilter;
import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.User;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Contract tests for the declarative {@link UserServiceClient} (API-05): the proxy built from
 * {@link UserServiceClientConfig}'s load-balanced builder is exercised against a stub HTTP server
 * for success, 404, 5xx, read timeout and request-id trace propagation.
 */
class UserServiceClientContractTest {

  private static final String USER_JSON =
      "{\"userId\":\"u-1\",\"username\":\"alice\",\"email\":\"alice@example.com\","
          + "\"password\":null,\"rank\":null}";

  private HttpServer server;
  private final AtomicReference<String> lastRequestIdHeader = new AtomicReference<>();
  private volatile int stubStatus = HttpStatus.OK.value();
  private volatile String stubBody = USER_JSON;
  private volatile long stubDelayMillis = 0;

  @BeforeEach
  void startStubServer() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/v1/users",
        exchange -> {
          lastRequestIdHeader.set(
              exchange.getRequestHeaders().getFirst(ApiProblemDetails.REQUEST_ID_HEADER));
          if (stubDelayMillis > 0) {
            try {
              Thread.sleep(stubDelayMillis);
            } catch (InterruptedException interrupted) {
              Thread.currentThread().interrupt();
            }
          }
          byte[] body = stubBody.getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(stubStatus, body.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
          }
        });
    server.start();
  }

  @AfterEach
  void stopStubServer() {
    MDC.clear();
    server.stop(0);
  }

  private UserServiceClient client(Duration connectTimeout, Duration readTimeout) {
    RestClient.Builder builder =
        new UserServiceClientConfig()
            .loadBalancedRestClientBuilder(
                new RestClientBuilderConfigurer(), connectTimeout, readTimeout);
    RestClient restClient =
        builder.baseUrl("http://127.0.0.1:" + server.getAddress().getPort()).build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserServiceClient.class);
  }

  @Test
  void successReturnsTheUser() {
    User user = client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1");

    assertThat(user.getUserId()).isEqualTo("u-1");
    assertThat(user.getUsername()).isEqualTo("alice");
    assertThat(user.getEmail()).isEqualTo("alice@example.com");
  }

  @Test
  void notFoundSurfacesAsHttpStatusCodeException() {
    stubStatus = HttpStatus.NOT_FOUND.value();
    stubBody = "{\"detail\":\"User not found\"}";

    assertThatThrownBy(
            () -> client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("missing"))
        .isInstanceOf(HttpStatusCodeException.class)
        .satisfies(exception ->
            assertThat(((HttpStatusCodeException) exception).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void serverErrorSurfacesAsHttpStatusCodeException() {
    stubStatus = HttpStatus.SERVICE_UNAVAILABLE.value();
    stubBody = "{\"detail\":\"user service unavailable\"}";

    assertThatThrownBy(() -> client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1"))
        .isInstanceOf(HttpStatusCodeException.class)
        .satisfies(exception ->
            assertThat(((HttpStatusCodeException) exception).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
  }

  @Test
  void slowDownstreamFailsFastOnReadTimeout() {
    stubDelayMillis = 1000;

    assertThatThrownBy(() -> client(Duration.ofSeconds(2), Duration.ofMillis(100)).findById("u-1"))
        .isInstanceOf(ResourceAccessException.class);
  }

  @Test
  void requestIdIsPropagatedToTheDownstreamCall() {
    MDC.put(RequestIdFilter.MDC_KEY, "trace-123");

    client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1");

    assertThat(lastRequestIdHeader.get()).isEqualTo("trace-123");
  }
}
