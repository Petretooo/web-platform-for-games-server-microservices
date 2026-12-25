package com.platform.hangman.repository.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.hangman.model.HangmanGame;
import java.util.HashSet;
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
 * GAME-11: the pessimistic game lock against a real MySQL. Two concurrent {@code
 * getForUpdate} submissions must serialize on the game row, so both try decrements are applied
 * instead of one overwriting the other. Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest(
    properties = {
      "spring.flyway.enabled=false",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect"
    })
class HangmanGameLockConcurrencyTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("hangman_lock")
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

  @Autowired private GameRepository gameRepository;

  @Autowired private HangmanGameDao gameDao;

  @Autowired private PlatformTransactionManager transactionManager;

  @Test
  void concurrentLockedSubmissionsBothApplyTheirTry() throws Exception {

    HangmanGame game = new HangmanGame();
    game.setNumberTries(5);
    game.setCurrentWord("APPLE");
    game.setHiddenWord("_____".toCharArray());
    game.setCharacters(new HashSet<>());
    game.setUsers(new HashSet<>());
    String gameId = gameRepository.save(game).getId();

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
              HangmanGame locked = gameDao.getForUpdate(gameId);
              locked.setNumberTries(locked.getNumberTries() - 1);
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
              HangmanGame locked = gameDao.getForUpdate(gameId);
              secondAcquiredBeforeRelease.set(!releaseCountedDown.get());
              locked.setNumberTries(locked.getNumberTries() - 1);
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
    assertThat(gameDao.get(gameId).getNumberTries())
        .as("both concurrent submissions must apply their try")
        .isEqualTo(3);
  }
}
