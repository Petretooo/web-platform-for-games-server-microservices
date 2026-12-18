package hangman.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

/**
 * Unit tests for {@link RestTemplateConfig}: the template bean is a plain, ready REST template.
 */
class RestTemplateConfigTest {

  @Test
  void shouldCreateRestTemplateBean() {

    RestTemplateConfig restTemplateConfig = new RestTemplateConfig();

    RestTemplate restTemplate = restTemplateConfig.restTemplate();

    assertNotNull(restTemplate);
  }
}
