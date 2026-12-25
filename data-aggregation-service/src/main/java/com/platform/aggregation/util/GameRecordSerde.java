package com.platform.aggregation.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.aggregation.dto.GameRecord;
import java.io.IOException;
import java.util.Map;
import org.apache.kafka.common.serialization.Deserializer;
import org.apache.kafka.common.serialization.Serde;
import org.apache.kafka.common.serialization.Serializer;

/**
 * The stream serde configured as the default value serde in application.yml: game records travel
 * through the Kafka Streams topology as JSON.
 */
public class GameRecordSerde implements Serde<GameRecord> {

  /**
   * JSON mapper shared by the inner serializer and deserializer.
   */
  private final ObjectMapper objectMapper = new ObjectMapper();

  /**
   * {@inheritDoc}
   */
  @Override
  public void configure(Map<String, ?> configs, boolean isKey) {}

  /**
   * {@inheritDoc}
   */
  @Override
  public Serializer<GameRecord> serializer() {
    return new GameRecordJsonSerializer();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Deserializer<GameRecord> deserializer() {
    return new GameRecordJsonDeserializer();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void close() {}

  /**
   * Writes game records as JSON for the streams topology.
   */
  private class GameRecordJsonSerializer implements Serializer<GameRecord> {

    /**
     * {@inheritDoc}
     */
    @Override
    public byte[] serialize(String topic, GameRecord data) {

      byte[] serializedRecord;
      try {
        serializedRecord = objectMapper.writeValueAsBytes(data);
      } catch (IOException exception) {
        throw new RuntimeException(exception);
      }
      return serializedRecord;
    }
  }

  /**
   * Reads game records from the JSON of the streams topology, null-safe for tombstones.
   */
  private class GameRecordJsonDeserializer implements Deserializer<GameRecord> {

    /**
     * {@inheritDoc}
     */
    @Override
    public GameRecord deserialize(String topic, byte[] data) {

      boolean dataPresent = data != null;
      if (!dataPresent) {
        return null;
      }

      GameRecord gameRecord;
      try {
        gameRecord = objectMapper.readValue(data, GameRecord.class);
      } catch (IOException exception) {
        throw new RuntimeException(exception);
      }
      // EVT-02: legacy records without an envelope are normalized here, before the topology
      // sees them; unsupported envelope versions are rejected.
      return LegacyGameRecordAdapter.normalize(gameRecord);
    }
  }
}
