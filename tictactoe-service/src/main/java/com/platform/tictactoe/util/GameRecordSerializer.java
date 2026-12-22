package com.platform.tictactoe.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.tictactoe.dto.GameRecord;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Kafka value serializer writing game records as JSON to the record topics. Referenced by class
 * name from the Kafka producer configuration — the class name must not change.
 */
public class GameRecordSerializer implements Serializer<GameRecord> {

  /**
   * JSON mapper writing the records.
   */
  private final ObjectMapper objectMapper = new ObjectMapper();

  /**
   * {@inheritDoc}
   */
  @Override
  public byte[] serialize(String topic, GameRecord data) {

    byte[] recordBytes;
    try {
      recordBytes = objectMapper.writeValueAsBytes(data);
    } catch (JsonProcessingException exception) {
      throw new SerializationException("Error serializing GameRecord", exception);
    }
    return recordBytes;
  }
}
