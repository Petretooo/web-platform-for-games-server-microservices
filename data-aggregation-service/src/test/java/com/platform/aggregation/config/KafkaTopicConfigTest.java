package com.platform.aggregation.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link KafkaTopicConfig}: the pipeline provisions the three per-game record topics
 * plus the status topic, under the exact names the game services produce and consume.
 */
class KafkaTopicConfigTest {

  private KafkaTopicConfig kafkaTopicConfig = new KafkaTopicConfig();

  @Test
  void testThePipelineProvisionsTheTicTacToeTopic() {

    NewTopic ticTacToeTopic = kafkaTopicConfig.ticTacToeDataTopic();

    String topicName = ticTacToeTopic.name();
    assertThat(topicName).isEqualTo(KafkaTopics.TIC_TAC_TOE);
  }

  @Test
  void testThePipelineProvisionsTheHangmanTopic() {

    NewTopic hangmanTopic = kafkaTopicConfig.hangmanDataTopic();

    String topicName = hangmanTopic.name();
    assertThat(topicName).isEqualTo(KafkaTopics.HANGMAN);
  }

  @Test
  void testThePipelineProvisionsTheDotsAndBoxesTopic() {

    NewTopic dotsAndBoxesTopic = kafkaTopicConfig.dotsAndBoxesDataTopic();

    String topicName = dotsAndBoxesTopic.name();
    assertThat(topicName).isEqualTo(KafkaTopics.DOTS_AND_BOXES);
  }

  @Test
  void testThePipelineProvisionsTheDataAggregationTopic() {

    NewTopic dataAggregationTopic = kafkaTopicConfig.dataAggregationDataTopic();

    String topicName = dataAggregationTopic.name();
    assertThat(topicName).isEqualTo(KafkaTopics.DATA_AGGREGATION);
  }
}
