package multiplayer.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

/**
 * Unit tests for {@link RestTemplateConfig}: the multiplayer service's REST template is a plain
 * template calling the dots-and-boxes game service.
 */
class RestTemplateConfigTest {

  private final RestTemplateConfig restTemplateConfig = new RestTemplateConfig();

  @Test
  void testRestTemplateCreatesThePlainTemplate() {

    RestTemplate restTemplate = restTemplateConfig.restTemplate();

    assertThat(restTemplate).isNotNull();
  }
}
