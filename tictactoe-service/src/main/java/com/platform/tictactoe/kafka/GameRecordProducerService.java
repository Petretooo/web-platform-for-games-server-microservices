package com.platform.tictactoe.kafka;

import com.platform.tictactoe.dto.GameRecord;
import com.platform.tictactoe.util.GameMode;
import com.platform.tictactoe.util.GameTitle;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * The producer publishing one stats record per tic-tac-toe endpoint hit. Wire contract: the topic
 * name, the record key and the record payload must not change.
 */
@Component
public class GameRecordProducerService {

  /**
   * The topic every tic-tac-toe stats record is published to. Wire contract: must not change.
   */
  static final String GAME_STATS_DATA_TOPIC = "ticTacToeStatsDataTopic";

  /**
   * The record key every tic-tac-toe record is published under.
   */
  static final String TIC_TAC_TOE_RECORD_KEY = "TICTACTOE";

  /**
   * The status reported for a published record.
   */
  static final String SUCCESS_STATUS = "SUCCESS";

  /**
   * The producer sending the records.
   */
  private final KafkaTemplate<String, GameRecord> kafkaTemplate;

  /**
   * Constructs the producer over the Kafka template.
   *
   * @param kafkaTemplate the template publishing the records
   */
  public GameRecordProducerService(KafkaTemplate<String, GameRecord> kafkaTemplate) {

    this.kafkaTemplate = kafkaTemplate;
  }

  /**
   * Publishes one SUCCESS record for the given endpoint.
   *
   * @param endpoint the endpoint the record is published for
   */
  public void sendGameRecord(String endpoint) {

    String ticTacToeKey = GameTitle.TICTACTOE.name();

    GameRecord gameRecord =
        new GameRecord(GameTitle.TICTACTOE, GameMode.MULTIPLAYER, null, endpoint, SUCCESS_STATUS);

    kafkaTemplate.send(GAME_STATS_DATA_TOPIC, ticTacToeKey, gameRecord);
  }
}
