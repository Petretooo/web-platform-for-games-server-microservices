package hangman.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * The configuration providing the HTTP client the service uses to call the other services of the
 * platform (user service, aggregation service).
 */
@Configuration
public class RestTemplateConfig {

  /**
   * Builds the load-balanced REST template resolving service names through Eureka.
   *
   * @return the load-balanced template for inter-service calls
   */
  @Bean
  @LoadBalanced
  public RestTemplate restTemplate() {
    return new RestTemplate();
  }
}
