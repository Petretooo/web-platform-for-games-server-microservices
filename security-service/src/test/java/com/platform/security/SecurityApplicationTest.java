package com.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Boots the security application context and verifies the core beans are wired.
 *
 * <p>No persistence auto-configurations are needed: this module declares no JPA entity or
 * repository and opens no datasource (MIG-01 removed the unused data-jpa/MySQL/Postgres
 * dependencies), so the context boots hermetically with only Eureka disabled.
 */
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "eureka.client.enabled=false",
      // SEC-05: no committed secret default remains; tests inject their own.
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
class SecurityApplicationTest {

  @Autowired private ApplicationContext applicationContext;

  @Autowired private MockMvc mockMvc;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    String[] expectedBeanNames = {
      "authController",
      "authServiceImpl",
      "webSecurityConfig",
      "userServiceClientConfig",
      "jwtProvider",
      "jwtAuthEntryPoint",
      "userDetailsServiceImpl",
      "sessionSecurityContextRepository"
    };

    for (String beanName : expectedBeanNames) {
      assertThat(applicationContext.containsBean(beanName)).isTrue();
    }
  }

  /**
   * Publishes this service's OpenAPI document (API-04) to target/openapi/ so
   * scripts/generate-openapi-specs.sh can copy it into docs/openapi/ and the
   * breaking-change check can diff it against the committed baseline.
   */
  @Test
  void testApiDocsAreWrittenForPublication() throws Exception {

    String apiDocs =
        mockMvc
            .perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

    Path specDir = Path.of("target", "openapi");
    Files.createDirectories(specDir);
    Files.writeString(specDir.resolve("security-service.json"), apiDocs);
  }
}
