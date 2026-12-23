package com.platform.chat.config;

import com.platform.chat.client.DotsAndBoxesGameServiceClient;
import com.platform.chat.client.HangmanGameServiceClient;
import com.platform.chat.client.TicTacToeGameServiceClient;
import com.platform.chat.client.UserServiceClient;
import com.platform.common.api.RequestIdPropagatingInterceptor;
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
 * HTTP client wiring for chat room membership checks (CHAT-02): load-balanced {@link RestClient}s
 * (hosts resolved through Eureka) backing the declarative user and game-service clients.
 */
@Configuration
public class GameServiceClientsConfig {

  /**
   * Creates the load-balanced REST client builder, applying Boot's REST client customizations.
   *
   * @param configurer Boot's REST client builder customizations
   * @return the load-balanced builder used for the membership clients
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
   * Creates the declarative user service client used to resolve principals to user ids.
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

  /**
   * Creates the declarative tic-tac-toe game service client used for room lookups.
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy loading tic-tac-toe rooms
   */
  @Bean
  public TicTacToeGameServiceClient ticTacToeGameServiceClient(
      @LoadBalanced RestClient.Builder builder) {
    RestClient restClient = builder.baseUrl("http://tictactoe-service").build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(TicTacToeGameServiceClient.class);
  }

  /**
   * Creates the declarative hangman game service client used for room lookups.
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy loading hangman rooms
   */
  @Bean
  public HangmanGameServiceClient hangmanGameServiceClient(
      @LoadBalanced RestClient.Builder builder) {
    RestClient restClient = builder.baseUrl("http://hangman-service").build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(HangmanGameServiceClient.class);
  }

  /**
   * Creates the declarative dots-and-boxes game service client used for room lookups.
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy loading dots-and-boxes rooms
   */
  @Bean
  public DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient(
      @LoadBalanced RestClient.Builder builder) {
    RestClient restClient = builder.baseUrl("http://dots-and-boxes-service").build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(DotsAndBoxesGameServiceClient.class);
  }
}
