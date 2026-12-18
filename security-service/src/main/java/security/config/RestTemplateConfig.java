package security.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * The REST wiring of the service: the authentication and the user details service call the user
 * service with the load-balanced template declared here.
 */
@Configuration
public class RestTemplateConfig {

  /**
   * Creates the load-balanced template resolving the user-service name through Eureka.
   *
   * @return the template used for the user lookups and the user creation
   */
  @Bean
  @LoadBalanced
  public RestTemplate restTemplate() {

    RestTemplate restTemplate = new RestTemplate();
    return restTemplate;
  }
}
