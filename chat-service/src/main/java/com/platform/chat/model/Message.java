package com.platform.chat.model;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A chat message as persisted in MongoDB. History reads are "all messages of a room, oldest
 * first", served by the compound index on room id and timestamp.
 */
@Document("messages")
@Getter
@Setter
@CompoundIndexes({
  @CompoundIndex(name = "room_id_timestamp_idx", def = "{'roomId': 1, 'timestamp': 1}")
})
public class Message {

  /**
   * MongoDB document id.
   */
  @Id private String id;

  /**
   * Id of the game room the message belongs to.
   */
  private String roomId;

  /**
   * Username of the client that sent the message.
   */
  private String sender;

  /**
   * Username of the client the message is addressed to.
   */
  private String recipient;

  /**
   * The message text.
   */
  // Field name matches the type name on purpose: the getter is the JSON /
  // document key of the chat wire contract (CI-04 PMD suppression).
  @SuppressWarnings("PMD.AvoidFieldNameMatchingTypeName")
  private String message;

  /**
   * The send time, persisted so history returns real dates instead of dropping them.
   */
  private Instant timestamp;

  /**
   * Constructs an empty message for persistence and field-by-field population.
   */
  public Message() {}
}
