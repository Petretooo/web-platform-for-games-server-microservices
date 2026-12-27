package com.platform.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Contract test for the ARC-01 bounded-context map: {@code docs/context-map.json} is the single
 * source of truth, so every module must belong to exactly one context, owned data must have
 * exactly one owner, synchronous dependencies must be acyclic and must never reach analytics or
 * cross between game services, and each module's {@code application.yml} must actually use the
 * store the manifest assigns it (and no store at all for store-less modules).
 */
class ContextMapTest {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private static final Set<String> GAME_SERVICES =
      Set.of("hangman-service", "tictactoe-service", "dots-and-boxes-service");

  @Test
  void contextMapCoversExactlyTheFiveContextsPlusPlatform() throws Exception {

    JsonNode manifest = loadManifest();

    List<String> contextIds = new ArrayList<>();
    for (JsonNode context : manifest.get("contexts")) {
      contextIds.add(context.get("id").asText());
    }

    assertThat(contextIds)
        .containsExactlyInAnyOrder(
            "identity", "games", "matchmaking", "chat", "analytics", "platform");
  }

  @Test
  void everyModuleBelongsToExactlyOneContext() throws Exception {

    JsonNode manifest = loadManifest();
    Map<String, String> moduleToContext = new HashMap<>();
    for (JsonNode context : manifest.get("contexts")) {
      for (JsonNode module : context.get("modules")) {
        assertThat(moduleToContext.putIfAbsent(module.asText(), context.get("id").asText()))
            .as("module %s appears in two contexts", module.asText())
            .isNull();
      }
    }

    assertThat(moduleToContext).hasSize(13);
    for (JsonNode module : manifest.get("modules")) {
      assertThat(moduleToContext)
          .as("module %s context", module.get("id").asText())
          .containsEntry(module.get("id").asText(), module.get("context").asText());
    }
  }

  @Test
  void ownedDataHasExactlyOneOwner() throws Exception {

    JsonNode manifest = loadManifest();
    Set<String> owned = new HashSet<>();
    for (JsonNode context : manifest.get("contexts")) {
      for (JsonNode data : context.get("ownedData")) {
        assertThat(owned.add(data.asText()))
            .as("owned data %s claimed by two contexts", data.asText())
            .isTrue();
      }
    }
    assertThat(owned).isNotEmpty();
  }

  @Test
  void synchronousDependenciesAreAcyclicAndNeverReachAnalytics() throws Exception {

    JsonNode manifest = loadManifest();
    Map<String, List<String>> dependencies = new HashMap<>();
    for (JsonNode context : manifest.get("contexts")) {
      for (JsonNode module : context.get("modules")) {
        dependencies.put(module.asText(), new ArrayList<>());
      }
      for (JsonNode dependency : context.get("synchronousDependencies")) {
        for (JsonNode module : context.get("modules")) {
          // A module calling itself (e.g. security-service -> user-service within Identity)
          // is not a dependency edge.
          if (!dependency.asText().equals(module.asText())) {
            dependencies.get(module.asText()).add(dependency.asText());
          }
        }
      }
    }

    assertThat(dependencies.values().stream().flatMap(List::stream))
        .doesNotContain("data-aggregation-service");
    assertThat(dependencies)
        .as("synchronous dependency graph must be acyclic")
        .satisfies(graph -> assertAcyclic(graph));

    for (String gameService : GAME_SERVICES) {
      assertThat(dependencies.get(gameService))
          .as("game service %s must not call another game service", gameService)
          .noneMatch(other -> GAME_SERVICES.contains(other) && !other.equals(gameService));
    }
  }

  @Test
  void applicationYmlFilesMatchTheManifestStores() throws Exception {

    JsonNode manifest = loadManifest();
    Path repoRoot = repoRoot();
    for (JsonNode module : manifest.get("modules")) {
      String id = module.get("id").asText();
      Path applicationYml = repoRoot.resolve(id).resolve("src/main/resources/application.yml");
      if (!Files.exists(applicationYml)) {
        // Libraries (game-commons) have no application.yml and must hold no store.
        assertThat(module.get("store").isNull()).as("%s must hold no store", id).isTrue();
        continue;
      }
      // INF-01: deployment endpoints live in profile files (application-local.yml,
      // application-compose.yml, application-prod.yml), not the base file, so the
      // store check scans every profile file of the module.
      Path resources = applicationYml.getParent();
      String content =
          java.util.stream.Stream.of(
                  "application.yml",
                  "application-local.yml",
                  "application-compose.yml",
                  "application-test.yml",
                  "application-prod.yml")
              .map(resources::resolve)
              .filter(Files::exists)
              .map(path -> {
                try {
                  return Files.readString(path);
                } catch (Exception e) {
                  throw new RuntimeException(e);
                }
              })
              .collect(java.util.stream.Collectors.joining("\n"));
      JsonNode store = module.get("store");
      if (store.isNull()) {
        assertThat(content)
            .as("%s must hold no datasource", id)
            .doesNotContain("jdbc:")
            .doesNotContain("mongodb://")
            .doesNotContain("bolt://");
      } else {
        assertThat(content).as("%s must use its manifest store", id).contains(store.asText());
      }
    }
  }

  @Test
  void dependencyAndForbiddenRulesAreDocumented() throws Exception {

    JsonNode manifest = loadManifest();

    assertThat(manifest.get("dependencyRules")).hasSizeGreaterThanOrEqualTo(4);
    assertThat(manifest.get("forbiddenRules")).hasSizeGreaterThanOrEqualTo(6);
    for (JsonNode context : manifest.get("contexts")) {
      assertThat(context.get("sourceOfTruth")).isNotEmpty();
      assertThat(context.get("invariants")).isNotEmpty();
    }
  }

  private static void assertAcyclic(Map<String, List<String>> graph) {

    Set<String> visiting = new HashSet<>();
    Set<String> visited = new HashSet<>();
    for (String node : graph.keySet()) {
      visit(node, graph, visiting, visited);
    }
  }

  private static void visit(
      String node, Map<String, List<String>> graph, Set<String> visiting, Set<String> visited) {

    if (visited.contains(node)) {
      return;
    }
    assertThat(visiting.add(node)).as("dependency cycle through %s", node).isTrue();
    for (String dependency : graph.getOrDefault(node, List.of())) {
      if (graph.containsKey(dependency)) {
        visit(dependency, graph, visiting, visited);
      }
    }
    visiting.remove(node);
    visited.add(node);
  }

  private static JsonNode loadManifest() throws Exception {

    return OBJECT_MAPPER.readTree(Files.readString(repoRoot().resolve("docs/context-map.json")));
  }

  private static Path repoRoot() {

    // Maven runs tests with the module directory as the working directory; fall back to the
    // repository root when the suite is launched from there.
    Path moduleRelative = Paths.get("..").toAbsolutePath();
    Path rootRelative = Paths.get(".").toAbsolutePath();
    return Files.exists(moduleRelative.resolve("docs/context-map.json"))
        ? moduleRelative
        : rootRelative;
  }
}
