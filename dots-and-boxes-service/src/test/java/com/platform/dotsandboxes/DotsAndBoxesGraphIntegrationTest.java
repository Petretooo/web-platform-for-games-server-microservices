package com.platform.dotsandboxes;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.kafka.GameRecordProducerService;
import com.platform.dotsandboxes.kafka.StatusListener;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.repository.dot.DotRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests against a real Neo4j container (QA-03): the board seeder populates the
 * graph on startup, and the Cypher repository queries walk the game → box → edge graph.
 * Kafka auto-configuration is excluded - this suite proves the graph persistence only.
 * Skipped automatically when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration,"
          + "org.springframework.boot.kafka.autoconfigure.KafkaStreamsAutoConfiguration"
    })
class DotsAndBoxesGraphIntegrationTest {

  private static final Neo4jContainer<?> NEO4J =
      new Neo4jContainer<>("neo4j:5").withAdminPassword("test-password");

  static {
    // Start eagerly: DynamicPropertySource is resolved while the Spring
    // context bootstraps, before @Testcontainers' @BeforeAll would run.
    NEO4J.start();
  }

  @DynamicPropertySource
  static void neo4jProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.neo4j.uri", NEO4J::getBoltUrl);
    registry.add("spring.neo4j.authentication.password", () -> "test-password");
  }

  @Autowired private DotRepository dotRepository;

  @Autowired private EdgeRepository edgeRepository;

  @Autowired private DotsAndBoxesGameRepository gameRepository;

  // Kafka auto-configuration is excluded above; the producer needs a
  // KafkaTemplate, so it is replaced by a mock for this graph-only suite.
  @MockitoBean private GameRecordProducerService gameRecordProducerService;

  // The @KafkaListener needs the container factory from Kafka auto-configuration.
  @MockitoBean private StatusListener statusListener;

  @Test
  void boardSeederPopulatesTheDotGraph() {
    assertThat(dotRepository.count()).isEqualTo(49);
    assertThat(dotRepository.findByXAxisAndYAxis("A", "1")).isPresent();
    assertThat(dotRepository.findByXAxisAndYAxis("G", "7")).isPresent();
    assertThat(dotRepository.findByXAxisAndYAxis("H", "1")).isEmpty();
  }

  @Test
  void edgeIdsAreFoundByWalkingTheGameGraph() {
    Dot from = dotRepository.findByXAxisAndYAxis("A", "1").orElseThrow();
    Dot to = dotRepository.findByXAxisAndYAxis("B", "1").orElseThrow();
    Box box = new Box();
    box.setBoxId("box-it-1");
    box.setBoxName("A1B1B2A2");
    box.setOrderBox(0);
    box.setBoxAvailable(true);
    Edge edge = new Edge();
    edge.setEdgeId("edge-it-1");
    edge.setBox(box);
    edge.setFromDot(from);
    edge.setToDot(to);
    edgeRepository.save(edge);

    Game game = new Game();
    game.setId("game-it-1");
    game.setBoxes(Set.of(box));
    gameRepository.save(game);

    assertThat(edgeRepository.findEdgeIdsByGameId("game-it-1")).containsExactly("edge-it-1");
    assertThat(edgeRepository.findAllByGameId("game-it-1"))
        .extracting(Edge::getEdgeId)
        .containsExactly("edge-it-1");
  }
}
