package dotsandboxes;

import static org.assertj.core.api.Assertions.assertThat;

import dotsandboxes.repository.box.BoxRepository;
import dotsandboxes.repository.dot.DotRepository;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import dotsandboxes.repository.gamebox.GameBoxRepository;
import dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import dotsandboxes.repository.gameuser.GameUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

/**
 * Boots the dots-and-boxes application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the JDBC/JPA/Flyway auto-configurations are excluded because the
 * application.yml points at a MySQL database that is not up in the test environment, the seven JPA
 * repositories the services need are mocked, and the Kafka listener is not auto-started because no
 * broker is up either.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "eureka.client.enabled=false",
      "spring.kafka.listener.auto-startup=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
          + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
          + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration,"
          + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"
    })
class DotsAndBoxesApplicationTest {

  @MockBean private DotsAndBoxesGameRoomRepository dotsAndBoxesGameRoomRepository;

  @MockBean private DotsAndBoxesGameRepository dotsAndBoxesGameRepository;

  @MockBean private DotRepository dotRepository;

  @MockBean private BoxRepository boxRepository;

  @MockBean private EdgeRepository edgeRepository;

  @MockBean private GameBoxRepository gameBoxRepository;

  @MockBean private GameUserRepository gameUserRepository;

  @Autowired private ApplicationContext applicationContext;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    String[] expectedBeanNames = {
      "multiplayerApi",
      "dotsAndBoxesApi",
      "gameServiceImpl",
      "gameRoomServiceImpl",
      "dotsAndBoxesMultiplayerServiceImpl",
      "gameRecordProducerService",
      "statusListener",
      "restTemplateConfig",
      "mySQLConfiguration"
    };

    for (String beanName : expectedBeanNames) {
      assertThat(applicationContext.containsBean(beanName)).isTrue();
    }
  }
}
