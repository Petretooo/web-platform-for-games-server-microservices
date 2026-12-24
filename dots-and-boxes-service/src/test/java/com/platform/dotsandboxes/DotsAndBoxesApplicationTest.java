package com.platform.dotsandboxes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.platform.dotsandboxes.config.BoardSeeder;
import com.platform.dotsandboxes.config.GraphMigrationRunner;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.dot.DotRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Boots the dots-and-boxes application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the Neo4j driver never connects because the five repositories and the
 * board seeder the services need are mocked, and the Kafka listener is not auto-started because no
 * broker is up either.
 */
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "eureka.client.enabled=false",
      "spring.kafka.listener.auto-startup=false",
      // SEC-05: no committed secret default remains; tests inject their own.
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef"
    })
class DotsAndBoxesApplicationTest {

  @MockitoBean private DotsAndBoxesGameRoomRepository dotsAndBoxesGameRoomRepository;

  @MockitoBean private DotsAndBoxesGameRepository dotsAndBoxesGameRepository;

  @MockitoBean private DotRepository dotRepository;

  @MockitoBean private BoxRepository boxRepository;

  @MockitoBean private EdgeRepository edgeRepository;

  @MockitoBean private BoardSeeder boardSeeder;

  @MockitoBean private GraphMigrationRunner graphMigrationRunner;

  @Autowired private ApplicationContext applicationContext;

  @Autowired private MockMvc mockMvc;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    String[] expectedBeanNames = {
      "dotsAndBoxesRoomController",
      "dotsAndBoxesGameController",
      "gameServiceImpl",
      "gameRoomServiceImpl",
      "dotsAndBoxesMultiplayerServiceImpl",
      "gameRecordProducerService",
      "statusListener",
      "userServiceClientConfig",
      "boardSeeder"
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
    Files.writeString(specDir.resolve("dots-and-boxes-service.json"), apiDocs);
  }
}
