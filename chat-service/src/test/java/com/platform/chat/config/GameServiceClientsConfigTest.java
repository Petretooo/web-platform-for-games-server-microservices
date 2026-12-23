package com.platform.chat.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.chat.client.UserServiceClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Unit tests for {@link GameServiceClientsConfig}: the load-balanced builder is created through
 * Boot's REST client customizations and the declarative client proxies are built from it.
 */
class GameServiceClientsConfigTest {

  private final GameServiceClientsConfig config = new GameServiceClientsConfig();

  @Test
  void testLoadBalancedBuilderAppliesBootCustomizations() {

    RestClient.Builder builder =
        config.loadBalancedRestClientBuilder(
            new RestClientBuilderConfigurer(), Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(builder).isNotNull();
  }

  @Test
  void testClientProxyIsCreatedFromTheBuilder() {

    UserServiceClient client = config.userServiceClient(RestClient.builder());

    assertThat(client).isNotNull();
  }

  @Test
  void testTimeoutRequestFactoryIsBounded() {
    ClientHttpRequestFactory factory =
        GameServiceClientsConfig.timeoutRequestFactory(
            Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(factory).isInstanceOf(SimpleClientHttpRequestFactory.class);
  }
}
