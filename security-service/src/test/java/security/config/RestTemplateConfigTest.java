package security.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

/**
 * Unit tests for {@link RestTemplateConfig}: the load-balanced template bean is a plain, ready
 * REST template.
 */
class RestTemplateConfigTest {

  @Test
  void testRestTemplateBeanIsCreated() {

    RestTemplateConfig restTemplateConfig = new RestTemplateConfig();

    RestTemplate restTemplate = restTemplateConfig.restTemplate();

    assertThat(restTemplate).isNotNull();
  }
}
