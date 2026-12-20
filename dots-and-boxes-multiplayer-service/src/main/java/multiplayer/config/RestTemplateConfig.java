package multiplayer.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * The HTTP client the multiplayer service calls the dots-and-boxes game service with: room
 * lookups and game-check posts travel over this template.
 */
@Configuration
public class RestTemplateConfig {

  /**
   * Creates the REST template used by the multiplayer service layer.
   *
   * @return the template calling the dots-and-boxes game service
   */
  @Bean
  @LoadBalanced
  public RestTemplate restTemplate() {

    RestTemplate restTemplate = new RestTemplate();
    return restTemplate;
  }
}
