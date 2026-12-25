package com.platform.aggregation.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link KafkaTopicConfig} (EVT-03): the pipeline provisions the three per-game
 * record topics plus the status topic, under the exact names the game services produce and
 * consume, with explicit partitions, replication factor and retention instead of broker
 * defaults.
 */
class KafkaTopicConfigTest {

  private final KafkaTopicConfig kafkaTopicConfig = new KafkaTopicConfig();

  @Test
  void testThePipelineProvisionsTheTicTacToeTopic() {

    NewTopic ticTacToeTopic = kafkaTopicConfig.ticTacToeDataTopic();

    assertThat(ticTacToeTopic.name()).isEqualTo(KafkaTopics.TIC_TAC_TOE);
    assertThat(ticTacToeTopic.numPartitions()).isEqualTo(KafkaTopicConfig.DEFAULT_PARTITIONS);
    assertThat(ticTacToeTopic.replicationFactor())
        .isEqualTo(KafkaTopicConfig.DEFAULT_REPLICATION_FACTOR);
    assertThat(ticTacToeTopic.configs())
        .containsEntry("retention.ms", String.valueOf(KafkaTopicConfig.DEFAULT_RETENTION_MS))
        .containsEntry("cleanup.policy", "delete");
  }

  @Test
  void testThePipelineProvisionsTheHangmanTopic() {

    NewTopic hangmanTopic = kafkaTopicConfig.hangmanDataTopic();

    assertThat(hangmanTopic.name()).isEqualTo(KafkaTopics.HANGMAN);
    assertThat(hangmanTopic.numPartitions()).isEqualTo(KafkaTopicConfig.DEFAULT_PARTITIONS);
    assertThat(hangmanTopic.replicationFactor())
        .isEqualTo(KafkaTopicConfig.DEFAULT_REPLICATION_FACTOR);
    assertThat(hangmanTopic.configs())
        .containsEntry("retention.ms", String.valueOf(KafkaTopicConfig.DEFAULT_RETENTION_MS))
        .containsEntry("cleanup.policy", "delete");
  }

  @Test
  void testThePipelineProvisionsTheDotsAndBoxesTopic() {

    NewTopic dotsAndBoxesTopic = kafkaTopicConfig.dotsAndBoxesDataTopic();

    assertThat(dotsAndBoxesTopic.name()).isEqualTo(KafkaTopics.DOTS_AND_BOXES);
    assertThat(dotsAndBoxesTopic.numPartitions()).isEqualTo(KafkaTopicConfig.DEFAULT_PARTITIONS);
    assertThat(dotsAndBoxesTopic.replicationFactor())
        .isEqualTo(KafkaTopicConfig.DEFAULT_REPLICATION_FACTOR);
    assertThat(dotsAndBoxesTopic.configs())
        .containsEntry("retention.ms", String.valueOf(KafkaTopicConfig.DEFAULT_RETENTION_MS))
        .containsEntry("cleanup.policy", "delete");
  }

  @Test
  void testThePipelineProvisionsTheDataAggregationTopic() {

    NewTopic dataAggregationTopic = kafkaTopicConfig.dataAggregationDataTopic();

    assertThat(dataAggregationTopic.name()).isEqualTo(KafkaTopics.DATA_AGGREGATION);
    assertThat(dataAggregationTopic.numPartitions())
        .isEqualTo(KafkaTopicConfig.DEFAULT_STATUS_PARTITIONS);
    assertThat(dataAggregationTopic.replicationFactor())
        .isEqualTo(KafkaTopicConfig.DEFAULT_REPLICATION_FACTOR);
    assertThat(dataAggregationTopic.configs())
        .containsEntry("retention.ms", String.valueOf(KafkaTopicConfig.DEFAULT_STATUS_RETENTION_MS))
        .containsEntry("cleanup.policy", "delete");
  }

  @Test
  void testProductionValuesRaisePartitionsReplicationAndRetention() {

    KafkaTopicConfig production =
        new KafkaTopicConfig(6, (short) 3, 2_592_000_000L, 1, 604_800_000L);

    NewTopic recordTopic = production.hangmanDataTopic();
    assertThat(recordTopic.numPartitions()).isEqualTo(6);
    assertThat(recordTopic.replicationFactor()).isEqualTo((short) 3);
    assertThat(recordTopic.configs()).containsEntry("retention.ms", "2592000000");

    NewTopic statusTopic = production.dataAggregationDataTopic();
    assertThat(statusTopic.numPartitions()).isEqualTo(1);
    assertThat(statusTopic.replicationFactor()).isEqualTo((short) 3);
    assertThat(statusTopic.configs()).containsEntry("retention.ms", "604800000");
  }
}
