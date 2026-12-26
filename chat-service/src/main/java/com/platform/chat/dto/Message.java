package com.platform.chat.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.platform.chat.util.GameRoomStatus;
import lombok.Getter;
import lombok.Setter;

/**
 * A chat message as it travels between client and server: the sender and receiver usernames, the
 * message text, the send time as a string, and the chat room status event it carries. The
 * {@code id} is the persisted MongoDB document id (CHAT-04): it gives every message a stable
 * identity for ordering, pagination and client-side de-duplication, and is null on messages the
 * client has not sent yet.
 */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class Message {

  /**
   * Persisted MongoDB document id; null for messages the client has not sent yet.
   */
  private String id;

  /**
   * Username of the client that sent the message.
   */
  private String senderName;

  /**
   * Username of the client the message is addressed to.
   */
  private String receiverName;

  /**
   * The message text.
   */
  // Field name matches the type name on purpose: the getter is the JSON /
  // document key of the chat wire contract (CI-04 PMD suppression).
  @SuppressWarnings("PMD.AvoidFieldNameMatchingTypeName")
  private String message;

  /**
   * The send time as an ISO-8601 string; null for messages persisted without a timestamp.
   */
  private String date;

  /**
   * The chat room status event this message travels with (JOIN, MESSAGE or LEAVE).
   */
  private GameRoomStatus status;

  /**
   * Constructs an empty message for deserialization and field-by-field population.
   */
  public Message() {}
}
