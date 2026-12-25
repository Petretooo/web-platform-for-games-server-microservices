package com.platform.tictactoe.repository.gameroom;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.repository.game.TicTacToeGameRepository;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * GAME-11: the pessimistic room lock against a real MySQL. A second {@code
 * findByGameRoomIdForUpdate} must block until the first transaction commits, and must then see
 * the committed state - so concurrent joins/moves cannot lose updates or overfill a room.
 * Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(
    properties = {
      "spring.flyway.enabled=false",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect"
    })
class TicTacToeRoomLockConcurrencyTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("tictactoe_lock")
          .withUsername("root")
          .withPassword("root");

  static {
    MYSQL.start();
  }

  @DynamicPropertySource
  static void datasourceProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
    registry.add("spring.datasource.username", MYSQL::getUsername);
    registry.add("spring.datasource.password", MYSQL::getPassword);
  }

  @Autowired private TicTacToeGameRoomRepository gameRoomRepository;

  @Autowired private TicTacToeGameRepository gameRepository;

  @Autowired private PlatformTransactionManager transactionManager;

  @Test
  void secondLockedLoadWaitsForFirstCommitAndSeesItsChange() throws Exception {

    TicTacToeGame game = gameRepository.save(new TicTacToeGame());
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGame(game);
    room.setActive(true);
    room.setGameRoomName("lock-test");
    room.setGameTitle("TICTACTOE");
    room.setFirstUserSymbol("X");
    room.setSecondUserSymbol("O");
    String roomId = gameRoomRepository.save(room).getGameRoomId();

    CountDownLatch lockHeld = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    AtomicBoolean releaseCountedDown = new AtomicBoolean(false);
    AtomicBoolean secondAcquiredBeforeRelease = new AtomicBoolean(false);
    AtomicReference<Throwable> failure = new AtomicReference<>();

    TransactionTemplate tx = new TransactionTemplate(transactionManager);

    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      var first =
          executor.submit(() -> {
            tx.executeWithoutResult(status -> {
              TicTacToeGameRoom locked = gameRoomRepository.findByGameRoomIdForUpdate(roomId);
              locked.setActive(false);
              lockHeld.countDown();
              try {
                release.await(10, TimeUnit.SECONDS);
              } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
              }
              releaseCountedDown.set(true);
            });
          });
      assertThat(lockHeld.await(10, TimeUnit.SECONDS)).isTrue();

      var second =
          executor.submit(() -> {
            tx.executeWithoutResult(status -> {
              TicTacToeGameRoom locked = gameRoomRepository.findByGameRoomIdForUpdate(roomId);
              secondAcquiredBeforeRelease.set(!releaseCountedDown.get());
              assertThat(locked.isActive()).isFalse();
              locked.setFirstUser("second-player");
            });
          });

      release.countDown();
      first.get(15, TimeUnit.SECONDS);
      second.get(15, TimeUnit.SECONDS);
    } catch (Exception e) {
      failure.set(e);
      throw e;
    } finally {
      executor.shutdownNow();
    }

    assertThat(failure.get()).isNull();
    assertThat(secondAcquiredBeforeRelease.get())
        .as("the second locked load must wait for the first transaction to commit")
        .isFalse();

    TicTacToeGameRoom after = gameRoomRepository.findByGameRoomId(roomId);
    assertThat(after.isActive()).isFalse();
    assertThat(after.getFirstUser()).isEqualTo("second-player");
  }
}
