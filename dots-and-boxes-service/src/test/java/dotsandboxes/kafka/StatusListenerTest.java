package dotsandboxes.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dotsandboxes.dto.GameRecord;
import dotsandboxes.utils.GameMode;
import dotsandboxes.utils.GameTitle;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link StatusListener}: a FAILURE status aborts the service with the fixed error,
 * every other status is acknowledged without a side effect.
 */
class StatusListenerTest {

  private static final String STATUS_TOPIC = "dataAggregationDataTopic";

  private static final String RECORD_KEY = "DOTSANDBOXES";

  private static final String ENDPOINT = "/api/v1/multiplayer/dotsandboxes/create";

  private static final String STATUS_SUCCESS = "SUCCESS";

  private static final String STATUS_FAILURE = "FAILURE";

  private static final String STATUS_PENDING = "PENDING";

  private static final String FAILURE_MESSAGE = "Data processing failed!";

  private final StatusListener statusListener = new StatusListener();

  @Test
  void testSuccessStatusIsAcknowledgedWithoutASideEffect() {

    ConsumerRecord<String, GameRecord> record = buildRecord(STATUS_SUCCESS);

    statusListener.receiveStatusUpdate(record);

    assertThat(record.value().getStatus()).isEqualTo(STATUS_SUCCESS);
  }

  @Test
  void testFailureStatusAbortsTheService() {

    ConsumerRecord<String, GameRecord> record = buildRecord(STATUS_FAILURE);

    assertThatThrownBy(() -> statusListener.receiveStatusUpdate(record))
        .isInstanceOf(IllegalAccessError.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testUnknownStatusIsAcknowledgedWithoutASideEffect() {

    ConsumerRecord<String, GameRecord> record = buildRecord(STATUS_PENDING);

    statusListener.receiveStatusUpdate(record);

    assertThat(record.value().getStatus()).isEqualTo(STATUS_PENDING);
  }

  /**
   * Builds one status record carrying the given status.
   *
   * @param status the processing status the record carries
   * @return the consumer record received by the listener
   */
  private ConsumerRecord<String, GameRecord> buildRecord(String status) {

    GameRecord recordValue =
        new GameRecord(GameTitle.DOTSANDBOXES, GameMode.MULTIPLAYER, null, ENDPOINT, status);
    return new ConsumerRecord<>(STATUS_TOPIC, 0, 0L, RECORD_KEY, recordValue);
  }
}
