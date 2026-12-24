package com.platform.dotsandboxes.config;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

/**
 * Versioned graph migrations for the Neo4j board graph (DB-06), the graph equivalent of the
 * Flyway migrations of the relational services. Each migration runs once, in version order, and
 * is recorded as a {@code SchemaMigration} node; a later startup skips applied versions. Runs
 * before {@link BoardSeeder} so the unique coordinate constraint exists when the seed MERGEs.
 *
 * <p>Failures are explicit: a migration that cannot apply (for example, a unique constraint
 * over coordinates still duplicated by referenced dots) aborts startup instead of being
 * swallowed, so a broken graph is never served silently.
 */
@Component
@Order(1)
public class GraphMigrationRunner implements ApplicationRunner {

  /**
   * One versioned migration: its version, a human-readable name and the Cypher statements to
   * run, in order, when the version has not been applied yet.
   */
  private record Migration(String version, String name, List<String> statements) {}

  private static final List<Migration> MIGRATIONS =
      List.of(
          new Migration(
              "V1",
              "dedupe-unreferenced-duplicate-dots",
              List.of(
                  "MATCH (d:Dot) "
                      + "WITH d.xAxis AS xAxis, d.yAxis AS yAxis, collect(d) AS dots "
                      + "WHERE size(dots) > 1 "
                      + "UNWIND dots[1..] AS duplicate "
                      + "WHERE NOT (duplicate)--() "
                      + "DELETE duplicate")),
          new Migration(
              "V2",
              "unique-identity-constraints",
              List.of(
                  "CREATE CONSTRAINT dot_coordinate_unique IF NOT EXISTS "
                      + "FOR (d:Dot) REQUIRE (d.xAxis, d.yAxis) IS UNIQUE",
                  "CREATE CONSTRAINT dot_id_unique IF NOT EXISTS "
                      + "FOR (d:Dot) REQUIRE d.dotId IS UNIQUE",
                  "CREATE CONSTRAINT game_id_unique IF NOT EXISTS "
                      + "FOR (g:Game) REQUIRE g.id IS UNIQUE",
                  "CREATE CONSTRAINT box_id_unique IF NOT EXISTS "
                      + "FOR (b:Box) REQUIRE b.boxId IS UNIQUE",
                  "CREATE CONSTRAINT edge_id_unique IF NOT EXISTS "
                      + "FOR (e:Edge) REQUIRE e.edgeId IS UNIQUE",
                  "CREATE CONSTRAINT player_user_id_unique IF NOT EXISTS "
                      + "FOR (p:Player) REQUIRE p.userId IS UNIQUE",
                  "CREATE CONSTRAINT game_room_id_unique IF NOT EXISTS "
                      + "FOR (r:GameRoom) REQUIRE r.gameRoomId IS UNIQUE")));

  private final Neo4jClient neo4jClient;

  /**
   * Constructs the migration runner over the Neo4j client.
   *
   * @param neo4jClient the client executing the migration Cypher
   */
  public GraphMigrationRunner(Neo4jClient neo4jClient) {

    this.neo4jClient = neo4jClient;
  }

  /**
   * Applies every pending migration in version order.
   *
   * @param args the application arguments; unused
   */
  @Override
  public void run(ApplicationArguments args) {

    Set<String> applied = appliedVersions();

    for (Migration migration : MIGRATIONS) {
      if (!applied.contains(migration.version())) {
        apply(migration);
      }
    }
  }

  private Set<String> appliedVersions() {

    return neo4jClient
        .query("MATCH (m:SchemaMigration) RETURN m.version AS version")
        .fetch()
        .all()
        .stream()
        .map(record -> (String) record.get("version"))
        .collect(Collectors.toSet());
  }

  private void apply(Migration migration) {

    for (String statement : migration.statements()) {
      neo4jClient.query(statement).run();
    }

    neo4jClient
        .query(
            "MERGE (m:SchemaMigration {version: $version}) "
                + "ON CREATE SET m.name = $name, m.appliedAt = $appliedAt")
        .bindAll(
            Map.of(
                "version",
                migration.version(),
                "name",
                migration.name(),
                "appliedAt",
                Instant.now().toString()))
        .run();
  }
}
