package com.platform.hangman;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * DB-02: Flyway migrations against a real MySQL container. A fresh install must migrate and
 * validate with no demo fixtures, and an upgrade from the V1.1.2 baseline (which still
 * contains the demo seeds) must converge to the same state. Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("hangman_flyway")
          .withUsername("root")
          .withPassword("root");

  static {
    MYSQL.start();
  }

  private Flyway flyway() {
    return Flyway.configure()
        .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
        .locations("classpath:db/migration")
        .load();
  }

  private Flyway flyway(String target) {
    return Flyway.configure()
        .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
        .locations("classpath:db/migration")
        .target(target)
        .load();
  }

  @BeforeEach
  void clean() {
    flyway().clean();
  }

  private long count(String sql) throws SQLException {
    try (Connection connection =
            DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        Statement statement = connection.createStatement();
        ResultSet resultSet = statement.executeQuery(sql)) {
      resultSet.next();
      return resultSet.getLong(1);
    }
  }

  @Test
  void freshInstallMigratesValidatesAndContainsNoDemoFixtures() throws SQLException {
    flyway().migrate();
    flyway().validate();

    assertThat(count("SELECT COUNT(*) FROM hangman_game")).isZero();
    assertThat(count("SELECT COUNT(*) FROM hangman_game_stats")).isZero();
    assertThat(count("SELECT COUNT(*) FROM user_stats")).isZero();
    assertThat(count("SELECT COUNT(*) FROM ranking")).isZero();
    assertThat(count("SELECT COUNT(*) FROM hangman_game_user")).isZero();
    // The word dictionary is production reference data and must survive.
    assertThat(count("SELECT COUNT(*) FROM word")).isGreaterThan(0);
  }

  @Test
  void upgradeFromSeedBaselineRemovesDemoFixtures() throws SQLException {
    flyway("1.1.2").migrate();
    assertThat(count("SELECT COUNT(*) FROM hangman_game")).isEqualTo(6);

    flyway().migrate();
    flyway().validate();

    assertThat(count("SELECT COUNT(*) FROM hangman_game")).isZero();
    assertThat(count("SELECT COUNT(*) FROM hangman_game_stats")).isZero();
    assertThat(count("SELECT COUNT(*) FROM user_stats")).isZero();
    assertThat(count("SELECT COUNT(*) FROM ranking")).isZero();
    assertThat(count("SELECT COUNT(*) FROM word")).isGreaterThan(0);
  }
}
