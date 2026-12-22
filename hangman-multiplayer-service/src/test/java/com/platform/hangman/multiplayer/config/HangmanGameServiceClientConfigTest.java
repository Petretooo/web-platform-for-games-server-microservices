package com.platform.hangman.multiplayer.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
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
        config.loadBalancedRestClientBuilder(new RestClientBuilderConfigurer());

    assertThat(builder).isNotNull();
  }

  @Test
  void testClientProxyIsCreatedFromTheBuilder() {

    HangmanGameServiceClient client =
        config.hangmanGameServiceClient(RestClient.builder(), "test-secret");

    assertThat(client).isNotNull();
  }
}
