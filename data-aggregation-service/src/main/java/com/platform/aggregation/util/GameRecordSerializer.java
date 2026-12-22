package com.platform.aggregation.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.aggregation.dto.GameRecord;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Kafka value serializer writing game records as JSON for the record topics and the status topic.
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

    byte[] serializedRecord;
    try {
      serializedRecord = objectMapper.writeValueAsBytes(data);
    } catch (JsonProcessingException exception) {
      throw new SerializationException("Error serializing GameRecord", exception);
    }
    return serializedRecord;
  }
}
