package com.platform.security.config;

import com.platform.security.client.UserServiceClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * The HTTP client wiring of the security service: a load-balanced {@link RestClient} (the
 * {@code user-service} host is resolved through Eureka, as the old {@code @LoadBalanced}
 * {@code RestTemplate} was) backing the declarative {@link UserServiceClient} proxy.
 */
@Configuration
public class UserServiceClientConfig {

  /**
   * The virtual host of the user service, resolved through Eureka by the load balancer.
   */
  static final String USER_SERVICE_BASE_URL = "http://user-service";

  /**
   * Creates the load-balanced REST client builder, applying Boot's REST client customizations.
   *
   * @param configurer Boot's REST client builder customizations
   * @return the load-balanced builder used for the user service client
   */
  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(RestClientBuilderConfigurer configurer) {
    return configurer.configure(RestClient.builder());
  }

  /**
   * Creates the declarative client proxy for the user service.
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy resolving and creating users
   */
  @Bean
  public UserServiceClient userServiceClient(
      @LoadBalanced RestClient.Builder builder,
      @Value("${platform.app.internalServiceSecret:}") String internalServiceSecret) {
    RestClient restClient =
        builder
            .baseUrl(USER_SERVICE_BASE_URL)
            .defaultHeader("X-Internal-Service", internalServiceSecret)
            .build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserServiceClient.class);
  }
}
