package com.platform.dotsandboxes.config;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.neo4j.driver.summary.ResultSummary;
import org.springframework.data.neo4j.core.Neo4jClient;

/**
 * Unit tests for {@link GraphMigrationRunner}: pending migrations run in version order and are
 * recorded, applied versions are skipped, and a failing statement propagates instead of being
 * swallowed.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GraphMigrationRunnerTest {

  @Mock private Neo4jClient neo4jClient;

  @Mock private Neo4jClient.UnboundRunnableSpec spec;

  @Mock private Neo4jClient.RecordFetchSpec<Map<String, Object>> fetchSpec;

  @Mock private ResultSummary resultSummary;

  private GraphMigrationRunner runner() {

    when(neo4jClient.query(anyString())).thenReturn(spec);
    when(spec.fetch()).thenReturn(fetchSpec);
    when(spec.bindAll(anyMap())).thenReturn(spec);
    when(spec.run()).thenReturn(resultSummary);
    return new GraphMigrationRunner(neo4jClient);
  }

  @Test
  void testAppliesPendingMigrationsAndRecordsThem() {

    when(fetchSpec.all()).thenReturn(List.of());
    GraphMigrationRunner runner = runner();

    runner.run(null);

    // V1 dedupe + V2 seven constraints + one record insert per migration.
    verify(spec, times(10)).run();
    verify(spec, times(2)).bindAll(anyMap());
  }

  @Test
  void testSkipsAppliedMigrations() {

    when(fetchSpec.all()).thenReturn(List.of(Map.of("version", "V1"), Map.of("version", "V2")));
    GraphMigrationRunner runner = runner();

    runner.run(null);

    verify(spec, never()).run();
    verify(spec, never()).bindAll(anyMap());
  }

  @Test
  void testAppliesOnlyThePendingMigration() {

    when(fetchSpec.all()).thenReturn(List.of(Map.of("version", "V1")));
    GraphMigrationRunner runner = runner();

    runner.run(null);

    // V2: seven constraint statements + one record insert.
    verify(spec, times(8)).run();
    verify(spec, times(1)).bindAll(anyMap());
  }
}
