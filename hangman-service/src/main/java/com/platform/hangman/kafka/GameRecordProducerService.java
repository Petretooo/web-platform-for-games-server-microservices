package com.platform.hangman.kafka;

import com.platform.hangman.dto.GameRecord;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.GameTitle;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * The Kafka producer publishing one game record every time a hangman game endpoint is hit, so the
 * data aggregation service can track platform activity.
 */
@Component
public class GameRecordProducerService {

  /**
   * The topic hangman records are published on. Wire contract: must not change.
   */
  static final String GAME_STATS_DATA_TOPIC = "hangmanStatsDataTopic";

  /**
   * The status stamped on every record this service publishes.
   */
  static final String SUCCESS_STATUS = "SUCCESS";

  /**
   * The record key identifying the hangman game on the topic.
   */
  static final String HANGMAN_KEY = GameTitle.HANGMAN.name();

  /**
   * The template publishing the records.
   */
  private final KafkaTemplate<String, GameRecord> kafkaTemplate;

  /**
   * Constructs the producer over the Kafka template.
   *
   * @param kafkaTemplate the template publishing the game records
   */
  public GameRecordProducerService(KafkaTemplate<String, GameRecord> kafkaTemplate) {
    this.kafkaTemplate = kafkaTemplate;
  }

  /**
   * Publishes one record for the hit endpoint: the hangman title, the given game mode, no user,
   * the endpoint and the success status.
   *
   * @param endpoint the game endpoint that was hit
   * @param gameMode the way the game is played
   */
  public void sendGameRecord(String endpoint, GameMode gameMode) {

    GameRecord gameRecord =
        new GameRecord(GameTitle.HANGMAN, gameMode, null, endpoint, SUCCESS_STATUS);

    kafkaTemplate.send(GAME_STATS_DATA_TOPIC, HANGMAN_KEY, gameRecord);
  }
}
