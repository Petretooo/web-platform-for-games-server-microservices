package com.platform.dotsandboxes;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.config.BoardSeeder;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.dot.DotRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Boots the dots-and-boxes application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the Neo4j driver never connects because the five repositories and the
 * board seeder the services need are mocked, and the Kafka listener is not auto-started because no
 * broker is up either.
 */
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

  @Autowired private ApplicationContext applicationContext;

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
}
