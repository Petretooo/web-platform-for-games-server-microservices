package com.platform.hangman;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.platform.hangman.repository.acceptedmove.AcceptedMoveRepository;
import com.platform.hangman.repository.completion.GameCompletionRepository;
import com.platform.hangman.repository.game.GameRepository;
import com.platform.hangman.repository.game.HangmanGameDao;
import com.platform.hangman.repository.gameroom.HangmanGameRoomRepository;
import com.platform.hangman.repository.gamestats.GameStatsDao;
import com.platform.hangman.repository.rank.RankingDao;
import com.platform.hangman.repository.symbol.SymbolDao;
import com.platform.hangman.repository.userstats.UserStatsDao;
import com.platform.hangman.repository.word.WordDao;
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
 * Boots the hangman application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the JDBC/JPA auto-configurations are excluded (Boot 4 package names)
 * because the application.yml points at a MySQL database that is not up in the test environment,
 * the eight repository and DAO types the services need are mocked (the mock on the DAO interfaces
 * replaces the implementation beans, so their injected EntityManagers are never needed), and the
 * Kafka listener is not auto-started because no broker is up either. Flyway is excluded too:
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
class HangmanApplicationTest {

  private static final String[] EXPECTED_BEAN_NAMES = {
    "hangmanApplication",
    "hangmanGameController",
    "hangmanRoomController",
    "wordController",
    "rankingController",
    "hangmanGameServiceImpl",
    "hangmanGameRoomServiceImpl",
    "hangmanMultiplayerServiceImpl",
    "wordServiceImpl",
    "rankServiceImpl",
    "gameStatsServiceImpl",
    "userStatsServiceImpl",
    "alphabetServiceImpl",
    "gameRecordProducerService",
    "statusListener",
    "userServiceClientConfig"
  };

  @MockitoBean private AcceptedMoveRepository acceptedMoveRepository;

  @MockitoBean private GameCompletionRepository gameCompletionRepository;

  @MockitoBean private GameRepository gameRepository;

  @MockitoBean private HangmanGameDao hangmanGameDao;

  @MockitoBean private HangmanGameRoomRepository hangmanGameRoomRepository;

  @MockitoBean private GameStatsDao gameStatsDao;

  @MockitoBean private RankingDao rankingDao;

  @MockitoBean private UserStatsDao userStatsDao;

  @MockitoBean private WordDao wordDao;

  @MockitoBean private SymbolDao symbolDao;

  @Autowired private ApplicationContext applicationContext;

  @Autowired private MockMvc mockMvc;

  @Test
  void shouldStartTheApplicationContext() {

    assertNotNull(applicationContext);
  }

  @Test
  void shouldWireEveryCoreBean() {

    for (String beanName : EXPECTED_BEAN_NAMES) {
      assertTrue(applicationContext.containsBean(beanName), "Missing bean: " + beanName);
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
    Files.writeString(specDir.resolve("hangman-service.json"), apiDocs);
  }
}
