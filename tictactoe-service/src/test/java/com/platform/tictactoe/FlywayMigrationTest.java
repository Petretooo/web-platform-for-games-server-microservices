package com.platform.tictactoe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * DB-02: Flyway migrations against a real MySQL container. This module has no seed fixtures;
 * the audit verifies a fresh install and an upgrade from the V1.0.0 baseline both migrate and
 * validate and end with the server-authoritative board column. Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.0")
          .withDatabaseName("tictactoe_flyway")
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

  private void execute(String sql) throws SQLException {
    try (Connection connection =
            DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        Statement statement = connection.createStatement()) {
      statement.executeUpdate(sql);
    }
  }

  private Set<String> explainKeys(String sql) throws SQLException {
    Set<String> keys = new HashSet<>();
    try (Connection connection =
            DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        Statement statement = connection.createStatement();
        ResultSet resultSet = statement.executeQuery("EXPLAIN " + sql)) {
      while (resultSet.next()) {
        String key = resultSet.getString("key");
        if (key != null) {
          keys.add(key);
        }
      }
    }
    return keys;
  }

  private long boardColumnCount() throws SQLException {
    return count(
        "SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() "
            + "AND TABLE_NAME = 'tictactoe_game' AND COLUMN_NAME = 'board'");
  }

  @Test
  void freshInstallMigratesValidatesAndHasBoardColumn() throws SQLException {
    flyway().migrate();
    flyway().validate();

    assertThat(boardColumnCount()).isEqualTo(1);
    assertThat(count("SELECT COUNT(*) FROM tictactoe_game")).isZero();
  }

  @Test
  void upgradeFromBaselineAddsBoardColumn() throws SQLException {
    flyway("1.0.0").migrate();
    assertThat(boardColumnCount()).isZero();

    flyway().migrate();
    flyway().validate();

    assertThat(boardColumnCount()).isEqualTo(1);
  }

  @Test
  void gameMembershipUniquenessAndForeignKeyAreEnforced() throws SQLException {
    flyway().migrate();
    execute("INSERT INTO tictactoe_game(game_id) VALUES('g1')");
    execute("INSERT INTO tictactoe_game_user(game_id, user_id) VALUES('g1', 'user-1')");

    // Same (game_id, user_id) twice: membership uniqueness.
    assertThatThrownBy(() ->
            execute("INSERT INTO tictactoe_game_user(game_id, user_id) VALUES('g1', 'user-1')"))
        .isInstanceOf(SQLException.class);
    // Unknown game: foreign key.
    assertThatThrownBy(() ->
            execute("INSERT INTO tictactoe_game_user(game_id, user_id) VALUES('nope', 'user-1')"))
        .isInstanceOf(SQLException.class);
  }

  @Test
  void explainUsesGameUserUserIndex() throws SQLException {
    flyway().migrate();

    assertThat(explainKeys("SELECT * FROM tictactoe_game_user WHERE user_id = 'user-1'"))
        .contains("idx_tictactoe_game_user_user");
  }
}
