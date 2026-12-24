package com.platform.aggregation;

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
 * DB-02: Flyway migrations against a real MySQL container. This module has no seed fixtures;
 * the audit verifies a fresh install and an upgrade from the V1.0.0 baseline both migrate and
 * validate and end with the DB-04 BIGINT counter. Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("aggregation_flyway")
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

  private String popularityCounterType() throws SQLException {
    try (Connection connection =
            DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        Statement statement = connection.createStatement();
        ResultSet resultSet =
            statement.executeQuery(
                "SELECT COLUMN_TYPE FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = "
                    + "DATABASE() AND TABLE_NAME = 'stats' AND COLUMN_NAME = 'popularity_counter'")) {
      resultSet.next();
      return resultSet.getString(1);
    }
  }

  @Test
  void freshInstallMigratesValidatesAndHasBigintCounter() throws SQLException {
    flyway().migrate();
    flyway().validate();

    assertThat(popularityCounterType()).isEqualTo("bigint");
  }

  @Test
  void upgradeFromBaselineWidensCounterToBigint() throws SQLException {
    flyway("1.0.0").migrate();
    assertThat(popularityCounterType()).isEqualTo("int");

    flyway().migrate();
    flyway().validate();

    assertThat(popularityCounterType()).isEqualTo("bigint");
  }
}
