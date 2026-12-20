package multiplayer.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * The REST wiring of the service: the multiplayer service calls the hangman game service with the
 * template declared here.
 */
@Configuration
public class RestTemplateConfig {

  /**
   * Creates the plain REST template calling the hangman game service.
   *
   * @return the template used for the room lookups and game checks
   */
  @Bean
  @LoadBalanced
  public RestTemplate restTemplate() {

    RestTemplate restTemplate = new RestTemplate();
    return restTemplate;
  }
}
