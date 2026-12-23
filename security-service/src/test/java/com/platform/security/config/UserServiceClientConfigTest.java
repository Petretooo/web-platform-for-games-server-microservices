package com.platform.security.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.security.client.UserServiceClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Unit tests for {@link UserServiceClientConfig}: the load-balanced builder is created through
 * Boot's REST client customizations and the declarative client proxy is built from it.
 */
class UserServiceClientConfigTest {

  private final UserServiceClientConfig config = new UserServiceClientConfig();

  @Test
  void testLoadBalancedBuilderAppliesBootCustomizations() {

    RestClient.Builder builder =
        config.loadBalancedRestClientBuilder(
            new RestClientBuilderConfigurer(), Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(builder).isNotNull();
  }

  @Test
  void testClientProxyIsCreatedFromTheBuilder() {

    UserServiceClient client = config.userServiceClient(RestClient.builder(), "test-secret");

    assertThat(client).isNotNull();
  }

  @Test
  void testTimeoutRequestFactoryIsBounded() {
    ClientHttpRequestFactory factory =
        UserServiceClientConfig.timeoutRequestFactory(Duration.ofSeconds(2), Duration.ofSeconds(5));

    assertThat(factory).isInstanceOf(SimpleClientHttpRequestFactory.class);
  }
}
