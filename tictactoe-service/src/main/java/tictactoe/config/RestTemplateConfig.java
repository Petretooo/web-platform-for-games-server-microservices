package tictactoe.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * The REST wiring of the service: the game-room and the multiplayer services call the user
 * service with the load-balanced template declared here.
 */
@Configuration
public class RestTemplateConfig {

  /**
   * Creates the load-balanced template resolving the user-service name through Eureka.
   *
   * @return the template used for the user lookups
   */
  @Bean
  @LoadBalanced
  public RestTemplate restTemplate() {

    RestTemplate restTemplate = new RestTemplate();
    return restTemplate;
  }
}
