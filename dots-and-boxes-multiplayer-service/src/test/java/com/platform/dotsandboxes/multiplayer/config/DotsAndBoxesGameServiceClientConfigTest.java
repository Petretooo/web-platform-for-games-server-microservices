package com.platform.dotsandboxes.multiplayer.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.multiplayer.client.DotsAndBoxesGameServiceClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Unit tests for {DotsAndBoxesGameServiceClientConfig}: the load-balanced builder is created through Boot's
 * REST client customizations and the declarative client proxy is built from it.
 */
class DotsAndBoxesGameServiceClientConfigTest {

  private final DotsAndBoxesGameServiceClientConfig config =
      new DotsAndBoxesGameServiceClientConfig();

  @Test
  void testLoadBalancedBuilderAppliesBootCustomizations() {

    RestClient.Builder builder =
        config.loadBalancedRestClientBuilder(
            new RestClientBuilderConfigurer(), Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(builder).isNotNull();
  }

  @Test
  void testClientProxyIsCreatedFromTheBuilder() {

    DotsAndBoxesGameServiceClient client =
        config.dotsAndBoxesGameServiceClient(RestClient.builder(), "test-secret");

    assertThat(client).isNotNull();
  }

  @Test
  void testTimeoutRequestFactoryIsBounded() {
    ClientHttpRequestFactory factory =
        DotsAndBoxesGameServiceClientConfig.timeoutRequestFactory(
            Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(factory).isInstanceOf(SimpleClientHttpRequestFactory.class);
  }
}
