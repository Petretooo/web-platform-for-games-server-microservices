package com.platform.tictactoe;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.tictactoe.repository.game.TicTacToeGameRepository;
import com.platform.tictactoe.repository.gameroom.TicTacToeGameRoomRepository;
import com.platform.tictactoe.repository.gameuser.TicTacToeGameUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Boots the tic-tac-toe application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the JDBC/JPA auto-configurations are excluded (Boot 4 package names)
 * because the application.yml points at a MySQL database that is not up in the test environment,
 * the three JPA repositories the services need are mocked, and the Kafka listener is not
 * auto-started because no broker is up either. Flyway is excluded too:
 * spring-boot-starter-flyway would otherwise run migrations against the absent MySQL.
 */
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

  @MockitoBean private TicTacToeGameRepository ticTacToeGameRepository;

  @MockitoBean private TicTacToeGameRoomRepository ticTacToeGameRoomRepository;

  @MockitoBean private TicTacToeGameUserRepository ticTacToeGameUserRepository;

  @Autowired private ApplicationContext applicationContext;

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
}
