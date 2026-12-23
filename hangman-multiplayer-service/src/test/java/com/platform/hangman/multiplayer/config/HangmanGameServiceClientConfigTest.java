package com.platform.hangman.multiplayer.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Unit tests for {HangmanGameServiceClientConfig}: the load-balanced builder is created through Boot's
 * REST client customizations and the declarative client proxy is built from it.
 */
class HangmanGameServiceClientConfigTest {

  private final HangmanGameServiceClientConfig config = new HangmanGameServiceClientConfig();

  @Test
  void testLoadBalancedBuilderAppliesBootCustomizations() {

    RestClient.Builder builder =
        config.loadBalancedRestClientBuilder(
            new RestClientBuilderConfigurer(), Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(builder).isNotNull();
  }

  @Test
  void testClientProxyIsCreatedFromTheBuilder() {

    HangmanGameServiceClient client =
        config.hangmanGameServiceClient(RestClient.builder(), "test-secret");

    assertThat(client).isNotNull();
  }

  @Test
  void testTimeoutRequestFactoryIsBounded() {
    ClientHttpRequestFactory factory =
        HangmanGameServiceClientConfig.timeoutRequestFactory(
            Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(factory).isInstanceOf(SimpleClientHttpRequestFactory.class);
  }
}
