package com.platform.dotsandboxes.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.dotsandboxes.dto.GameRecord;
import java.io.IOException;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;

/**
 * Kafka value deserializer reading game records from the JSON of the record topics. Referenced by
 * class name from the Kafka consumer configuration — the class name must not change.
 */
public class GameRecordDeserializer implements Deserializer<GameRecord> {

  /**
   * JSON mapper reading the records.
   */
  private final ObjectMapper objectMapper = new ObjectMapper();

  /**
   * {@inheritDoc}
   */
  @Override
  public GameRecord deserialize(String topic, byte[] data) {

    GameRecord gameRecord;
    try {
      gameRecord = objectMapper.readValue(data, GameRecord.class);
    } catch (IOException exception) {
      throw new SerializationException("Error deserializing GameRecord", exception);
    }
    return gameRecord;
  }
}
