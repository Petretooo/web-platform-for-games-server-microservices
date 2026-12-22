package com.platform.hangman.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.hangman.dto.GameRecord;
import java.io.IOException;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;

/**
 * Deserializes JSON bytes back into {@link GameRecord} values for the Kafka consumer. The class
 * name is referenced from application.yml (consumer value-deserializer), so it must stay in this
 * package under this name.
 */
public class GameRecordDeserializer implements Deserializer<GameRecord> {

  private static final String ERROR_MESSAGE = "Error deserializing GameRecord";

  /**
   * Converts the JSON bytes of one topic partition record back into a game record.
   *
   * @param topic the topic the record was consumed from (unused)
   * @param data the JSON bytes to deserialize
   * @return the deserialized game record
   * @throws SerializationException if the bytes are not a valid game record
   */
  @Override
  public GameRecord deserialize(String topic, byte[] data) {

    ObjectMapper mapper = new ObjectMapper();

    try {
      return mapper.readValue(data, GameRecord.class);
    } catch (IOException e) {
      throw new SerializationException(ERROR_MESSAGE, e);
    }
  }
}
