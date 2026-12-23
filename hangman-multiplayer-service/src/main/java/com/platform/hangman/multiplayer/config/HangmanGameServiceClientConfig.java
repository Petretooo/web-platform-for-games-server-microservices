package com.platform.hangman.multiplayer.config;

import com.platform.common.api.RequestIdPropagatingInterceptor;
import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import com.platform.hangman.multiplayer.client.UserServiceClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * The HTTP client wiring of the multiplayer service: a load-balanced {@link RestClient} (the
 * the hangman-service host is resolved through Eureka, as the old {@code @LoadBalanced}
 * {@code RestTemplate} was) backing the declarative {@link HangmanGameServiceClient} proxy.
 */
@Configuration
public class HangmanGameServiceClientConfig {

  /**
   * The virtual host of the hangman game service, resolved through Eureka by the load
   * balancer.
   */
  static final String BASE_URL = "http://hangman-service";

  /**
   * Creates the load-balanced REST client builder, applying Boot's REST client customizations.
   *
   * @param configurer Boot's REST client builder customizations
   * @return the load-balanced builder used for the game service client
   */
  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(
      RestClientBuilderConfigurer configurer,
      @Value("${platform.app.client.connect-timeout:2s}") Duration connectTimeout,
      @Value("${platform.app.client.read-timeout:5s}") Duration readTimeout) {
    return configurer
        .configure(RestClient.builder())
        .requestFactory(timeoutRequestFactory(connectTimeout, readTimeout))
        .requestInterceptor(new RequestIdPropagatingInterceptor());
  }

  /**
   * Creates the request factory bounding every client call: a hung downstream must fail fast
   * instead of blocking a request thread indefinitely (API-05).
   *
   * @param connectTimeout maximum time to wait for a connection
   * @param readTimeout maximum time to wait for a response
   * @return the timeout-bounded request factory
   */
  static ClientHttpRequestFactory timeoutRequestFactory(
      Duration connectTimeout, Duration readTimeout) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(connectTimeout);
    factory.setReadTimeout(readTimeout);
    return factory;
  }

  /**
   * Creates the declarative client proxy for the hangman game service.
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy calling the game service's room and game-check endpoints
   */
  @Bean
  public HangmanGameServiceClient hangmanGameServiceClient(
      @LoadBalanced RestClient.Builder builder,
      @Value("${platform.app.internalServiceSecret:}") String internalServiceSecret) {
    RestClient restClient =
        builder
            .baseUrl(BASE_URL)
            .defaultHeader("X-Internal-Service", internalServiceSecret)
            .build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(HangmanGameServiceClient.class);
  }

  /**
   * Creates the declarative user service client used to bind STOMP senders to the verified
   * handshake principal (SEC-02).
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy resolving usernames to user ids
   */
  @Bean
  public UserServiceClient userServiceClient(@LoadBalanced RestClient.Builder builder) {
    RestClient restClient = builder.baseUrl("http://user-service").build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserServiceClient.class);
  }
}
