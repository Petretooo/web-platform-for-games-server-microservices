package com.platform.aggregation.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.aggregation.dto.GameRecord;
import java.io.IOException;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.Deserializer;

/**
 * Kafka value deserializer reading game records from the JSON of the record topics.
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
    // EVT-02: legacy records without an envelope are normalized here, before any consumer
    // sees them; unsupported envelope versions are rejected.
    return LegacyGameRecordAdapter.normalize(gameRecord);
  }
}
