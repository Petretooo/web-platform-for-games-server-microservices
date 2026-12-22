package com.platform.dotsandboxes.kafka;

import com.platform.dotsandboxes.dto.GameRecord;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * The listener reading the processing status of the stats records from the aggregation topic. A
 * FAILURE record aborts the service; every other status is acknowledged by the aggregation service
 * itself and needs no further action here.
 */
@Component
public class StatusListener {

  /**
   * The consumer group of the listener. Wire contract: must not change.
   */
  static final String LISTENER_GROUP_ID = "dotsAndBoxesId";

  /**
   * The topic the aggregation service reports the processing status on. Wire contract: must not
   * change.
   */
  static final String STATUS_TOPIC = "dataAggregationDataTopic";

  /**
   * The status reported when a record was processed successfully.
   */
  private static final String STATUS_SUCCESS = "SUCCESS";

  /**
   * The status reported when processing a record failed.
   */
  private static final String STATUS_FAILURE = "FAILURE";

  /**
   * The error raised when processing a record failed.
   */
  private static final String FAILURE_MESSAGE = "Data processing failed!";

  /**
   * Receives one status record and aborts the service when the reported processing failed.
   *
   * @param record the status record received from the aggregation topic
   */
  @KafkaListener(groupId = LISTENER_GROUP_ID, topics = STATUS_TOPIC)
  public void receiveStatusUpdate(ConsumerRecord<String, GameRecord> record) {

    GameRecord recordValue = record.value();
    String status = recordValue.getStatus();

    switch (status) {
      case STATUS_SUCCESS:
        // The aggregation service already acknowledged the record itself; a
        // successful status carries no further side effect here.
        break;
      case STATUS_FAILURE:
        throw new IllegalAccessError(FAILURE_MESSAGE);
      default:
        break;
    }
  }
}
