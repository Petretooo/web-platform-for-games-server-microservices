package com.platform.hangman.config;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.platform.common.api.ApiProblemDetails;
import com.platform.common.api.RequestIdFilter;
import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.User;
import java.time.Duration;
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
 * Contract and fault-injection tests (API-05, QA-05) for the declarative
 * {@link UserServiceClient}: the proxy built from {@link UserServiceClientConfig}'s
 * load-balanced builder is exercised against a WireMock stub for success, 404, 5xx, malformed
 * bodies, read timeout, request-id trace propagation and path escaping.
 */
class UserServiceClientContractTest {

  private static final String USER_JSON =
      "{\"userId\":\"u-1\",\"username\":\"alice\",\"email\":\"alice@example.com\","
          + "\"password\":null,\"rank\":null}";

  private WireMockServer wireMock;

  @BeforeEach
  void startWireMock() {

    wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
    wireMock.start();
    com.github.tomakehurst.wiremock.client.WireMock.configureFor("localhost", wireMock.port());
  }

  @AfterEach
  void stopWireMock() {

    MDC.clear();
    wireMock.stop();
  }

  private UserServiceClient client(Duration connectTimeout, Duration readTimeout) {

    RestClient.Builder builder =
        new UserServiceClientConfig()
            .loadBalancedRestClientBuilder(
                new RestClientBuilderConfigurer(), connectTimeout, readTimeout);
    RestClient restClient = builder.baseUrl("http://localhost:" + wireMock.port()).build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserServiceClient.class);
  }

  @Test
  void successReturnsTheUser() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/u-1"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.OK.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody(USER_JSON)));

    User user = client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1");

    assertThat(user.getUserId()).isEqualTo("u-1");
    assertThat(user.getUsername()).isEqualTo("alice");
    assertThat(user.getEmail()).isEqualTo("alice@example.com");
  }

  @Test
  void notFoundSurfacesAsHttpStatusCodeException() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/missing"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.NOT_FOUND.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"detail\":\"User not found\"}")));

    assertThatThrownBy(
            () -> client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("missing"))
        .isInstanceOf(HttpStatusCodeException.class)
        .satisfies(exception ->
            assertThat(((HttpStatusCodeException) exception).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void serverErrorSurfacesAsHttpStatusCodeException() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/u-1"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.SERVICE_UNAVAILABLE.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"detail\":\"user service unavailable\"}")));

    assertThatThrownBy(() -> client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1"))
        .isInstanceOf(HttpStatusCodeException.class)
        .satisfies(exception ->
            assertThat(((HttpStatusCodeException) exception).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
  }

  @Test
  void malformedResponseSurfacesAsRestClientException() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/u-1"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.OK.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody("this is not json")));

    assertThatThrownBy(() -> client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1"))
        .isInstanceOf(org.springframework.web.client.RestClientException.class);
  }

  @Test
  void slowDownstreamFailsFastOnReadTimeout() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/u-1"))
            .willReturn(aResponse().withStatus(HttpStatus.OK.value()).withFixedDelay(1000)));

    assertThatThrownBy(() -> client(Duration.ofSeconds(2), Duration.ofMillis(100)).findById("u-1"))
        .isInstanceOf(ResourceAccessException.class);
  }

  @Test
  void requestIdIsPropagatedToTheDownstreamCall() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/u-1"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.OK.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody(USER_JSON)));

    MDC.put(RequestIdFilter.MDC_KEY, "trace-123");
    client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findById("u-1");

    verify(
        getRequestedFor(urlPathEqualTo("/api/v1/users/u-1"))
            .withHeader(ApiProblemDetails.REQUEST_ID_HEADER, equalTo("trace-123")));
  }

  @Test
  void usernameIsPathEscapedInTheLookup() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/a%2Fb"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.OK.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody(USER_JSON)));

    client(Duration.ofSeconds(2), Duration.ofSeconds(5)).findByUsername("a/b");

    verify(1, getRequestedFor(urlPathEqualTo("/api/v1/users/by-username/a%2Fb")));
  }
}
