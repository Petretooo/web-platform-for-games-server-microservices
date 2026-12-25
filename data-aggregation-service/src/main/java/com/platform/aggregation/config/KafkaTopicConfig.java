package com.platform.aggregation.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Provisions the Kafka topics the aggregation pipeline needs: the three per-game record topics
 * the game services produce, plus the status topic this service reports to (EVT-03).
 *
 * <p>Every topic is created explicitly here with the partition count, replication factor and
 * retention from the topic manifest ({@code docs/kafka-topics.json}); nothing relies on implicit
 * topic creation. The values come from {@code kafka.topics.*} properties: the local defaults
 * (single broker, replication 1) live in {@code application.yml} and the production profile
 * ({@code application-prod.yml}) raises partitions and replication and lengthens retention.
 * Changing a partition count after creation requires a broker-side alter; retention and cleanup
 * policy can be changed in place.
 */
@Configuration
public class KafkaTopicConfig {

  /** Default partitions for the per-game record topics (local profile). */
  public static final int DEFAULT_PARTITIONS = 3;

  /** Default replication factor (local profile: a single broker, explicitly non-HA). */
  public static final short DEFAULT_REPLICATION_FACTOR = 1;

  /** Default retention for the per-game record topics: 7 days in milliseconds. */
  public static final long DEFAULT_RETENTION_MS = 604_800_000L;

  /** Default partitions for the status topic (single constant key, so one partition suffices). */
  public static final int DEFAULT_STATUS_PARTITIONS = 1;

  /** Default retention for the status topic: 1 day in milliseconds. */
  public static final long DEFAULT_STATUS_RETENTION_MS = 86_400_000L;

  private final int partitions;

  private final short replicationFactor;

  private final long retentionMs;

  private final int statusPartitions;

  private final long statusRetentionMs;

  /**
   * Constructs the provisioning with the local defaults.
   */
  public KafkaTopicConfig() {
    this(
        DEFAULT_PARTITIONS,
        DEFAULT_REPLICATION_FACTOR,
        DEFAULT_RETENTION_MS,
        DEFAULT_STATUS_PARTITIONS,
        DEFAULT_STATUS_RETENTION_MS);
  }

  /**
   * Constructs the provisioning from the {@code kafka.topics.*} properties.
   *
   * @param partitions partitions for the per-game record topics
   * @param replicationFactor replication factor for every provisioned topic
   * @param retentionMs retention for the per-game record topics, in milliseconds
   * @param statusPartitions partitions for the status topic
   * @param statusRetentionMs retention for the status topic, in milliseconds
   */
  public KafkaTopicConfig(
      @Value("${kafka.topics.partitions:3}") int partitions,
      @Value("${kafka.topics.replication-factor:1}") short replicationFactor,
      @Value("${kafka.topics.retention-ms:604800000}") long retentionMs,
      @Value("${kafka.topics.status-partitions:1}") int statusPartitions,
      @Value("${kafka.topics.status-retention-ms:86400000}") long statusRetentionMs) {
    this.partitions = partitions;
    this.replicationFactor = replicationFactor;
    this.retentionMs = retentionMs;
    this.statusPartitions = statusPartitions;
    this.statusRetentionMs = statusRetentionMs;
  }

  /**
   * The tic-tac-toe record topic.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic ticTacToeDataTopic() {
    return recordTopic(KafkaTopics.TIC_TAC_TOE);
  }

  /**
   * The hangman record topic.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic hangmanDataTopic() {
    return recordTopic(KafkaTopics.HANGMAN);
  }

  /**
   * The dots-and-boxes record topic.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic dotsAndBoxesDataTopic() {
    return recordTopic(KafkaTopics.DOTS_AND_BOXES);
  }

  /**
   * The status topic this service reports to.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic dataAggregationDataTopic() {
    return TopicBuilder.name(KafkaTopics.DATA_AGGREGATION)
        .partitions(statusPartitions)
        .replicas(replicationFactor)
        .config("retention.ms", String.valueOf(statusRetentionMs))
        .config("cleanup.policy", "delete")
        .build();
  }

  private NewTopic recordTopic(String name) {
    return TopicBuilder.name(name)
        .partitions(partitions)
        .replicas(replicationFactor)
        .config("retention.ms", String.valueOf(retentionMs))
        .config("cleanup.policy", "delete")
        .build();
  }
}
