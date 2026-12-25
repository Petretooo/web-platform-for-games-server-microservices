package com.platform.aggregation.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;

/**
 * Contract test for the EVT-03 topic manifest: {@code docs/kafka-topics.json} is the single
 * source of truth, so the topics {@link KafkaTopicConfig} provisions must match the manifest's
 * local profile exactly (name, partitions, replication factor, retention, cleanup policy), and
 * the prod profile must be strictly more durable than local.
 */
class KafkaTopicManifestTest {

  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  @Test
  void provisionedTopicsMatchTheManifestLocalProfile() throws Exception {

    JsonNode manifest = loadManifest();
    Map<String, JsonNode> byName = new HashMap<>();
    for (JsonNode topic : manifest.get("topics")) {
      byName.put(topic.get("name").asText(), topic);
    }

    assertThat(byName)
        .containsKeys(
            KafkaTopics.TIC_TAC_TOE,
            KafkaTopics.DOTS_AND_BOXES,
            KafkaTopics.HANGMAN,
            KafkaTopics.DATA_AGGREGATION);

    KafkaTopicConfig config = new KafkaTopicConfig();
    assertMatchesLocalProfile(byName.get(KafkaTopics.TIC_TAC_TOE), config.ticTacToeDataTopic());
    assertMatchesLocalProfile(byName.get(KafkaTopics.HANGMAN), config.hangmanDataTopic());
    assertMatchesLocalProfile(
        byName.get(KafkaTopics.DOTS_AND_BOXES), config.dotsAndBoxesDataTopic());
    assertMatchesLocalProfile(
        byName.get(KafkaTopics.DATA_AGGREGATION), config.dataAggregationDataTopic());
  }

  @Test
  void prodProfileIsMoreDurableThanLocal() throws Exception {

    JsonNode manifest = loadManifest();
    for (JsonNode topic : manifest.get("topics")) {
      JsonNode local = topic.get("environments").get("local");
      JsonNode prod = topic.get("environments").get("prod");
      assertThat(prod.get("replicationFactor").asInt())
          .as("prod replication for %s", topic.get("name").asText())
          .isGreaterThan(local.get("replicationFactor").asInt());
      assertThat(prod.get("partitions").asInt())
          .as("prod partitions for %s", topic.get("name").asText())
          .isGreaterThanOrEqualTo(local.get("partitions").asInt());
      assertThat(prod.get("retentionMs").asLong())
          .as("prod retention for %s", topic.get("name").asText())
          .isGreaterThan(local.get("retentionMs").asLong());
      assertThat(prod.get("cleanupPolicy").asText()).isEqualTo("delete");
    }
  }

  @Test
  void perGameTopicsAreKeyedByAggregateIdAndTheStatusTopicByConstant() throws Exception {

    JsonNode manifest = loadManifest();
    for (JsonNode topic : manifest.get("topics")) {
      if (KafkaTopics.DATA_AGGREGATION.equals(topic.get("name").asText())) {
        assertThat(topic.get("keyStrategy").asText()).isEqualTo("constant:dataAggregationService");
      } else {
        assertThat(topic.get("keyStrategy").asText()).isEqualTo("aggregateId");
      }
    }
  }

  private static void assertMatchesLocalProfile(JsonNode manifestTopic, NewTopic provisioned) {

    JsonNode local = manifestTopic.get("environments").get("local");
    assertThat(provisioned.name()).isEqualTo(manifestTopic.get("name").asText());
    assertThat(provisioned.numPartitions()).isEqualTo(local.get("partitions").asInt());
    assertThat(provisioned.replicationFactor())
        .isEqualTo((short) local.get("replicationFactor").asInt());
    assertThat(provisioned.configs())
        .containsEntry("retention.ms", String.valueOf(local.get("retentionMs").asLong()))
        .containsEntry("cleanup.policy", local.get("cleanupPolicy").asText());
  }

  private static JsonNode loadManifest() throws Exception {

    // Maven runs tests with the module directory as the working directory; fall back to the
    // repository root when the suite is launched from there.
    Path moduleRelative = Paths.get("..", "docs", "kafka-topics.json").toAbsolutePath();
    Path rootRelative = Paths.get("docs", "kafka-topics.json").toAbsolutePath();
    Path manifestPath = Files.exists(moduleRelative) ? moduleRelative : rootRelative;
    return OBJECT_MAPPER.readTree(Files.readString(manifestPath));
  }
}
