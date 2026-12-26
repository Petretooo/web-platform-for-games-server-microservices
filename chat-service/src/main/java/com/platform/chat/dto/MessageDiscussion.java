package com.platform.chat.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.platform.chat.util.GameRoomStatus;
import java.util.List;
import lombok.Getter;

/**
 * One chat broadcast for a game room: the status event that produced it plus the messages
 * subscribers should apply (full history on JOIN, the single new message on MESSAGE, nothing on
 * LEAVE — a participant leaving preserves the existing history, CHAT-03). Built once by the chat
 * service and serialized to the room's subscribers.
 */
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class MessageDiscussion {

  /**
   * The chat room status event this discussion was produced by.
   */
  private final GameRoomStatus status;

  /**
   * The messages subscribers should apply after the event.
   */
  private final List<Message> messages;

  /**
   * Constructs a discussion for the given status event and message set.
   *
   * @param status the chat room status event that produced this discussion
   * @param messages the messages subscribers should apply after the event
   */
  public MessageDiscussion(GameRoomStatus status, List<Message> messages) {
    this.status = status;
    // Defensive copy: the broadcast must not change after construction.
    this.messages = messages == null ? List.of() : List.copyOf(messages);
  }
}
