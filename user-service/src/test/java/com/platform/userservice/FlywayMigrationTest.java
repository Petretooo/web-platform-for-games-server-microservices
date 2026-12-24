package com.platform.userservice;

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
 * validate with no demo credentials, and an upgrade from the V1.0.9 baseline (which still
 * contains the demo seeds) must converge to the same state. Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("user_service_flyway")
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
  void freshInstallMigratesValidatesAndContainsNoDemoUsers() throws SQLException {
    flyway().migrate();
    flyway().validate();

    assertThat(
            count(
                "SELECT COUNT(*) FROM user WHERE username IN "
                    + "('Petretooo', 'Krasimi551', 'ColdBlood', 'Yoda', 'Simonka')"))
        .isZero();
    // Reference data is production data and must survive.
    assertThat(count("SELECT COUNT(*) FROM role")).isGreaterThanOrEqualTo(3);
    assertThat(count("SELECT COUNT(*) FROM permission")).isEqualTo(4);
  }

  @Test
  void upgradeFromSeedBaselineRemovesDemoUsers() throws SQLException {
    flyway("1.0.9").migrate();
    assertThat(count("SELECT COUNT(*) FROM user WHERE username = 'Petretooo'")).isEqualTo(1);

    flyway().migrate();
    flyway().validate();

    assertThat(
            count(
                "SELECT COUNT(*) FROM user WHERE username IN "
                    + "('Petretooo', 'Krasimi551', 'ColdBlood', 'Yoda', 'Simonka')"))
        .isZero();
    assertThat(count("SELECT COUNT(*) FROM role")).isGreaterThanOrEqualTo(3);
  }
}
