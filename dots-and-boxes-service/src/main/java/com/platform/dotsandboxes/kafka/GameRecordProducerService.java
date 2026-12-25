package com.platform.dotsandboxes.kafka;

import com.platform.common.event.EventEnvelope;
import com.platform.dotsandboxes.dto.GameRecord;
import com.platform.dotsandboxes.util.GameMode;
import com.platform.dotsandboxes.util.GameTitle;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * The producer publishing one stats record per dots-and-boxes endpoint hit. Wire contract: the
 * topic name and the record payload must not change; records are keyed by the room id (EVT-03).
 */
@Component
public class GameRecordProducerService {

  /**
   * The topic every dots-and-boxes stats record is published to. Wire contract: must not change.
   */
  static final String GAME_STATS_DATA_TOPIC = "dotsAndBoxesStatsDataTopic";

  /**
   * The record key every dots-and-boxes record is published under.
   */
  static final String DOTS_AND_BOXES_RECORD_KEY = "DOTSANDBOXES";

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
    sendGameRecord(endpoint, DOTS_AND_BOXES_RECORD_KEY);
  }

  /**
   * Publishes one SUCCESS record for the given endpoint, stamped with a versioned event envelope
   * (EVT-02) whose {@code aggregateId} is the stable room key of the created room. The record is
   * keyed by that room id (EVT-03): Kafka hashes the key to a partition, so every record for the
   * same room lands on the same partition and is consumed in publish order, while different rooms
   * spread across partitions.
   *
   * @param endpoint the endpoint the record is published for
   * @param aggregateId the stable room key the event is about
   */
  public void sendGameRecord(String endpoint, String aggregateId) {

    GameRecord gameRecord =
        new GameRecord(
            GameTitle.DOTSANDBOXES, GameMode.MULTIPLAYER, null, endpoint, SUCCESS_STATUS);
    gameRecord.setEnvelope(
        EventEnvelope.create(EventEnvelope.TYPE_GAME_RECORD_CREATED, aggregateId));

    kafkaTemplate.send(GAME_STATS_DATA_TOPIC, aggregateId, gameRecord);
  }
}
