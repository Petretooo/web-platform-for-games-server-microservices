package com.platform.aggregation.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Provisions the Kafka topics the aggregation pipeline needs: the three per-game record topics
 * the multiplayer services produce, plus the status topic this service reports to.
 */
@Configuration
public class KafkaTopicConfig {

  /**
   * The tic-tac-toe record topic.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic ticTacToeDataTopic() {
    return TopicBuilder.name(KafkaTopics.TIC_TAC_TOE).build();
  }

  /**
   * The hangman record topic.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic hangmanDataTopic() {
    return TopicBuilder.name(KafkaTopics.HANGMAN).build();
  }

  /**
   * The dots-and-boxes record topic.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic dotsAndBoxesDataTopic() {
    return TopicBuilder.name(KafkaTopics.DOTS_AND_BOXES).build();
  }

  /**
   * The status topic this service reports to.
   *
   * @return the topic definition
   */
  @Bean
  public NewTopic dataAggregationDataTopic() {
    return TopicBuilder.name(KafkaTopics.DATA_AGGREGATION).build();
  }
}
