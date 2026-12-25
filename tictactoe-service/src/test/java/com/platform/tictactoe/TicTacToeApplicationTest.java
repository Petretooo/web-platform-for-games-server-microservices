package com.platform.tictactoe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.platform.tictactoe.repository.acceptedmove.AcceptedMoveRepository;
import com.platform.tictactoe.repository.game.TicTacToeGameRepository;
import com.platform.tictactoe.repository.gameroom.TicTacToeGameRoomRepository;
import com.platform.tictactoe.repository.gameuser.TicTacToeGameUserRepository;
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
 * Boots the tic-tac-toe application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the JDBC/JPA auto-configurations are excluded (Boot 4 package names)
 * because the application.yml points at a MySQL database that is not up in the test environment,
 * the three JPA repositories the services need are mocked, and the Kafka listener is not
 * auto-started because no broker is up either. Flyway is excluded too:
 * spring-boot-starter-flyway would otherwise run migrations against the absent MySQL.
 */
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.kafka.listener.auto-startup=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
          + "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration,"
          + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
    })
class TicTacToeApplicationTest {

  @MockitoBean private AcceptedMoveRepository acceptedMoveRepository;

  @MockitoBean private TicTacToeGameRepository ticTacToeGameRepository;

  @MockitoBean private TicTacToeGameRoomRepository ticTacToeGameRoomRepository;

  @MockitoBean private TicTacToeGameUserRepository ticTacToeGameUserRepository;

  @Autowired private ApplicationContext applicationContext;

  @Autowired private MockMvc mockMvc;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    String[] expectedBeanNames = {
      "ticTacToeRoomController",
      "ticTacToeGameController",
      "ticTacToeGameServiceImpl",
      "ticTacToeGameRoomServiceImpl",
      "ticTacToeMultiplayerServiceImpl",
      "gameRecordProducerService",
      "statusListener",
      "userServiceClientConfig"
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
    Files.writeString(specDir.resolve("tictactoe-service.json"), apiDocs);
  }
}
