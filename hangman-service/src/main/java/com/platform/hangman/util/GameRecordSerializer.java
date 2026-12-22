package com.platform.hangman.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.hangman.dto.GameRecord;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Serializer;

/**
 * Serializes {@link GameRecord} values to JSON bytes for the Kafka producer. The class name is
 * referenced from application.yml (producer value-serializer), so it must stay in this package
 * under this name.
 */
public class GameRecordSerializer implements Serializer<GameRecord> {

  private static final String ERROR_MESSAGE = "Error serializing GameRecord";

  /**
   * Converts one game record into its JSON byte representation.
   *
   * @param topic the topic the record is published to (unused)
   * @param data the record to serialize
   * @return the JSON bytes of the record
   * @throws SerializationException if the record cannot be converted to JSON
   */
  @Override
  public byte[] serialize(String topic, GameRecord data) {

    ObjectMapper mapper = new ObjectMapper();

    try {
      return mapper.writeValueAsBytes(data);
    } catch (JsonProcessingException e) {
      throw new SerializationException(ERROR_MESSAGE, e);
    }
  }
}
