package com.platform.tictactoe.multiplayer.config;

import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * The HTTP client wiring of the multiplayer service: a load-balanced {@link RestClient} (the
 * {@code tictactoe-service} host is resolved through Eureka, as the old {@code @LoadBalanced}
 * {@code RestTemplate} was) backing the declarative {@link TicTacToeGameServiceClient} proxy.
 */
@Configuration
public class TicTacToeGameServiceClientConfig {

  /**
   * The virtual host of the tictactoe game service, resolved through Eureka by the load balancer.
   */
  static final String TIC_TAC_TOE_SERVICE_BASE_URL = "http://tictactoe-service";

  /**
   * Creates the load-balanced REST client builder, applying Boot's REST client customizations.
   *
   * @param configurer Boot's REST client builder customizations
   * @return the load-balanced builder used for the game service client
   */
  @Bean
  @LoadBalanced
  public RestClient.Builder loadBalancedRestClientBuilder(RestClientBuilderConfigurer configurer) {
    return configurer.configure(RestClient.builder());
  }

  /**
   * Creates the declarative client proxy for the tictactoe game service.
   *
   * @param builder the load-balanced REST client builder
   * @return the proxy calling the game service's room and game-check endpoints
   */
  @Bean
  public TicTacToeGameServiceClient ticTacToeGameServiceClient(
      @LoadBalanced RestClient.Builder builder,
      @Value("${platform.app.internalServiceSecret:}") String internalServiceSecret) {
    RestClient restClient =
        builder
            .baseUrl(TIC_TAC_TOE_SERVICE_BASE_URL)
            .defaultHeader("X-Internal-Service", internalServiceSecret)
            .build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(TicTacToeGameServiceClient.class);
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
