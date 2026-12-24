package com.platform.hangman;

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

  @Test
  void userStatsPrimaryKeyRejectsDuplicateIds() throws SQLException {
    flyway().migrate();
    execute(
        "INSERT INTO user_stats(user_stats_id, score, word, user_id) "
            + "VALUES('s1', 100, 'JAVA', 'user-1')");

    assertThatThrownBy(() ->
            execute(
                "INSERT INTO user_stats(user_stats_id, score, word, user_id) "
                    + "VALUES('s1', 200, 'JAVA', 'user-2')"))
        .isInstanceOf(SQLException.class);
  }

  @Test
  void gameMembershipUniquenessAndForeignKeysAreEnforced() throws SQLException {
    flyway().migrate();
    execute(
        "INSERT INTO hangman_game(game_id, number_tries, current_word, hidden_word) "
            + "VALUES('g1', 5, 'JAVA', 'JAVA')");
    execute("INSERT INTO hangman_game_user(game_id, user_id) VALUES('g1', 'user-1')");

    // Same (game_id, user_id) twice: membership uniqueness.
    assertThatThrownBy(
            () -> execute("INSERT INTO hangman_game_user(game_id, user_id) VALUES('g1', 'user-1')"))
        .isInstanceOf(SQLException.class);
    // Unknown game: foreign key.
    assertThatThrownBy(() ->
            execute("INSERT INTO hangman_game_user(game_id, user_id) VALUES('nope', 'user-1')"))
        .isInstanceOf(SQLException.class);
    // One stats row per game: UNIQUE(game_id).
    execute(
        "INSERT INTO hangman_game_stats(game_stats_id, is_word_found, wrong_tries, game_start, "
            + "game_end, game_result, game_id) VALUES('gs1', true, 0, current_date, current_date, "
            + "'WON', 'g1')");
    assertThatThrownBy(() ->
            execute(
                "INSERT INTO hangman_game_stats(game_stats_id, is_word_found, wrong_tries, "
                    + "game_start, game_end, game_result, game_id) VALUES('gs2', true, 0, "
                    + "current_date, current_date, 'WON', 'g1')"))
        .isInstanceOf(SQLException.class);
  }

  @Test
  void explainUsesLookupIndexes() throws SQLException {
    flyway().migrate();

    assertThat(explainKeys("SELECT * FROM user_stats WHERE user_id = 'user-1'"))
        .contains("idx_user_stats_user_id");
    assertThat(explainKeys("SELECT * FROM ranking WHERE id_user_rank = 'user-1'"))
        .contains("idx_ranking_user");
    assertThat(explainKeys("SELECT * FROM hangman_game_user WHERE user_id = 'user-1'"))
        .contains("idx_hangman_game_user_user");
  }
}
