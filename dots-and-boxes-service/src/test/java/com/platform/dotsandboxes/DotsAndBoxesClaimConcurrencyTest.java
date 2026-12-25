package com.platform.dotsandboxes;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.kafka.GameRecordProducerService;
import com.platform.dotsandboxes.kafka.StatusListener;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * GAME-12 acceptance against a real Neo4j container: parallel claims of the same room produce
 * exactly one accepted move, a stale-version claim loses without touching the board, and a
 * parallel close finalizes the room exactly once. Skipped automatically when Docker is
 * unavailable.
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
class DotsAndBoxesClaimConcurrencyTest {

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

  @Autowired private DotsAndBoxesGameRoomRepository gameRoomRepository;

  @MockitoBean private GameRecordProducerService gameRecordProducerService;

  @MockitoBean private StatusListener statusListener;

  private GameRoom seedRoom(String roomId) {
    GameRoom room = new GameRoom();
    room.setGameRoomId(roomId);
    room.setGameRoomName(roomId);
    room.setActive(true);
    room.setFirstUser("first-user");
    room.setSecondUser("second-user");
    room.setCurrentTurnUserId("first-user");
    room.setVersion(0L);
    return gameRoomRepository.save(room);
  }

  @Test
  void parallelClaimsOfTheSameEdgeProduceExactlyOneAcceptedMove() throws Exception {
    seedRoom("room-claim-race");

    ExecutorService executor = Executors.newFixedThreadPool(8);
    CountDownLatch startGate = new CountDownLatch(1);
    List<Future<Boolean>> claims = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      claims.add(
          executor.submit(() -> {
            startGate.await();
            return gameRoomRepository.claimMove("room-claim-race", 0L, "first-user").isPresent();
          }));
    }
    startGate.countDown();
    executor.shutdown();
    assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

    long accepted = 0;
    for (Future<Boolean> claim : claims) {
      if (claim.get()) {
        accepted++;
      }
    }
    assertThat(accepted).isEqualTo(1);
    assertThat(gameRoomRepository.findByGameRoomId("room-claim-race").getVersion()).isEqualTo(1L);
  }

  @Test
  void staleVersionClaimLosesWithoutTouchingTheBoard() {
    seedRoom("room-stale-claim");
    assertThat(gameRoomRepository.claimMove("room-stale-claim", 0L, "first-user")).isPresent();

    // The version has moved on: a claim validated against the old read loses.
    assertThat(gameRoomRepository.claimMove("room-stale-claim", 0L, "first-user")).isEmpty();
    // An off-turn claim loses too, and the board state is untouched.
    assertThat(gameRoomRepository.claimMove("room-stale-claim", 1L, "second-user")).isEmpty();

    GameRoom room = gameRoomRepository.findByGameRoomId("room-stale-claim");
    assertThat(room.getVersion()).isEqualTo(1L);
    assertThat(room.isActive()).isTrue();
    assertThat(room.getCurrentTurnUserId()).isEqualTo("first-user");
  }

  @Test
  void parallelClosesFinalizeTheRoomExactlyOnce() throws Exception {
    seedRoom("room-close-race");

    ExecutorService executor = Executors.newFixedThreadPool(4);
    CountDownLatch startGate = new CountDownLatch(1);
    List<Future<Boolean>> closes = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      closes.add(
          executor.submit(() -> {
            startGate.await();
            return gameRoomRepository.closeRoomIfActive("room-close-race").isPresent();
          }));
    }
    startGate.countDown();
    executor.shutdown();
    assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

    long closed = 0;
    for (Future<Boolean> close : closes) {
      if (close.get()) {
        closed++;
      }
    }
    assertThat(closed).isEqualTo(1);
    assertThat(gameRoomRepository.findByGameRoomId("room-close-race").isActive()).isFalse();
  }
}
