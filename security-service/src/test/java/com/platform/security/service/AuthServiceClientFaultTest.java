package com.platform.security.service;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.platform.security.client.UserServiceClient;
import com.platform.security.config.UserServiceClientConfig;
import com.platform.security.dto.request.SignUpForm;
import com.platform.security.service.jwt.JwtProvider;
import com.platform.security.util.UserServiceException;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Fault-injection tests (QA-05) for the security service's user-service client: WireMock stubs
 * delayed, missing, malformed and erroring downstream responses, and the tests pin how
 * {@link AuthServiceImpl} maps each failure - 404 means a free username, 5xx/timeout/malformed
 * bodies are upstream failures, a duplicate create is a 409, and a failed mutation is never
 * retried. The client is the real declarative proxy built from
 * {@link UserServiceClientConfig}'s timeout-bounded builder.
 */
class AuthServiceClientFaultTest {

  private static final String CREATED_JSON =
      "{\"userId\":\"u-2\",\"username\":\"bob\",\"email\":\"bob@example.com\","
          + "\"password\":null,\"roles\":[],\"userStats\":null,\"rank\":null}";

  private WireMockServer wireMock;

  private AuthServiceImpl authService;

  @BeforeEach
  void startWireMock() {

    wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
    wireMock.start();
    com.github.tomakehurst.wiremock.client.WireMock.configureFor("localhost", wireMock.port());

    UserServiceClient client = client(Duration.ofSeconds(2), Duration.ofMillis(300));
    PasswordEncoder encoder = mock(PasswordEncoder.class);
    when(encoder.encode("password123")).thenReturn("$2b$12$hashed");
    authService =
        new AuthServiceImpl(
            mock(AuthenticationManager.class), client, encoder, mock(JwtProvider.class));
  }

  @AfterEach
  void stopWireMock() {

    wireMock.stop();
  }

  @Test
  void freeUsernameAndSuccessfulCreateRegisters() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/bob"))
            .willReturn(aResponse().withStatus(HttpStatus.NOT_FOUND.value())));
    stubFor(
        post(urlPathEqualTo("/api/v1/users"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.CREATED.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody(CREATED_JSON)));

    SignUpOutcome outcome = authService.registerUser(signUp("bob", "bob@example.com"));

    assertThat(outcome).isEqualTo(SignUpOutcome.SUCCESS);
    verify(1, getRequestedFor(urlPathEqualTo("/api/v1/users/by-username/bob")));
    verify(1, postRequestedFor(urlPathEqualTo("/api/v1/users")));
  }

  @Test
  void lookupServerErrorIsAnUpstreamFailure() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/bob"))
            .willReturn(aResponse().withStatus(HttpStatus.SERVICE_UNAVAILABLE.value())));

    assertThatThrownBy(() -> authService.registerUser(signUp("bob", "bob@example.com")))
        .isInstanceOf(UserServiceException.class);
  }

  @Test
  void delayedLookupFailsFastOnReadTimeout() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/bob"))
            .willReturn(aResponse().withStatus(HttpStatus.OK.value()).withFixedDelay(2000)));

    assertThatThrownBy(() -> authService.registerUser(signUp("bob", "bob@example.com")))
        .isInstanceOf(UserServiceException.class)
        .hasCauseInstanceOf(ResourceAccessException.class);
  }

  @Test
  void malformedLookupResponseIsAnUpstreamFailure() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/bob"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.OK.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody("this is not json")));

    assertThatThrownBy(() -> authService.registerUser(signUp("bob", "bob@example.com")))
        .isInstanceOf(UserServiceException.class)
        .hasCauseInstanceOf(RestClientException.class);
  }

  @Test
  void duplicateCreateIsAConflict() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/bob"))
            .willReturn(aResponse().withStatus(HttpStatus.NOT_FOUND.value())));
    stubFor(
        post(urlPathEqualTo("/api/v1/users"))
            .willReturn(aResponse().withStatus(HttpStatus.CONFLICT.value())));

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> authService.registerUser(signUp("bob", "bob@example.com")));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void failedCreateIsNotRetried() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/bob"))
            .willReturn(aResponse().withStatus(HttpStatus.NOT_FOUND.value())));
    stubFor(
        post(urlPathEqualTo("/api/v1/users"))
            .willReturn(aResponse().withStatus(HttpStatus.INTERNAL_SERVER_ERROR.value())));

    assertThatThrownBy(() -> authService.registerUser(signUp("bob", "bob@example.com")))
        .isInstanceOf(UserServiceException.class);

    verify(1, postRequestedFor(urlPathEqualTo("/api/v1/users")));
  }

  @Test
  void usernameIsPathEscapedInTheLookup() {

    stubFor(
        get(urlPathEqualTo("/api/v1/users/by-username/a%2Fb"))
            .willReturn(aResponse().withStatus(HttpStatus.NOT_FOUND.value())));
    stubFor(
        post(urlPathEqualTo("/api/v1/users"))
            .willReturn(
                aResponse()
                    .withStatus(HttpStatus.CREATED.value())
                    .withHeader("Content-Type", "application/json")
                    .withBody(CREATED_JSON)));

    authService.registerUser(signUp("a/b", "a-b@example.com"));

    verify(1, getRequestedFor(urlPathEqualTo("/api/v1/users/by-username/a%2Fb")));
  }

  private static SignUpForm signUp(String username, String email) {

    return new SignUpForm(username, email, Set.of(), "password123");
  }

  private UserServiceClient client(Duration connectTimeout, Duration readTimeout) {

    RestClient.Builder builder =
        new UserServiceClientConfig()
            .loadBalancedRestClientBuilder(
                new RestClientBuilderConfigurer(), connectTimeout, readTimeout);
    RestClient restClient =
        builder
            .baseUrl("http://localhost:" + wireMock.port())
            .defaultHeader("X-Internal-Service", "test-secret")
            .build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserServiceClient.class);
  }
}
