package com.platform.aggregation.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.platform.aggregation.repository.StatsRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end proof of the published OpenAPI document (API-04): springdoc serves the statistics
 * operation at {@code /v3/api-docs} with the Bearer security scheme, and the public operation
 * carries no security requirement.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@TestPropertySource(
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.kafka.streams.application-id=data-aggregation-service-test",
      "spring.kafka.streams.state-dir=/tmp/kafka-streams-data-aggregation-test/",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
          + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
          + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
    })
class StatisticsOpenApiDocsTest {

  @MockitoBean private StatsRepository statsRepository;

  @Autowired private MockMvc mockMvc;

  @Test
  void testApiDocsPublishStatisticsOperationAsPublic() throws Exception {

    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.info.title").value("Statistics API"))
        .andExpect(jsonPath("$.paths['/api/v1/statistics'].get").exists())
        .andExpect(jsonPath("$.paths['/api/v1/statistics'].get.security").isEmpty())
        .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
  }
}
