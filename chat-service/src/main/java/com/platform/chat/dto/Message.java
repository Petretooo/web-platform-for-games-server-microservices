package com.platform.chat.dto;

import com.platform.chat.util.GameRoomStatus;
import lombok.Getter;
import lombok.Setter;

/**
 * A chat message as it travels between client and server: the sender and receiver usernames, the
 * message text, the send time as a string, and the chat room status event it carries.
 */
@Getter
@Setter
public class Message {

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
