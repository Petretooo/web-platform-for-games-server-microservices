package com.platform.chat.util;

/**
 * The chat room status events that travel with every chat message over the room's STOMP topic.
 */
public enum GameRoomStatus {

  /**
   * A client joins the room; the room's full history is sent back as catch-up.
   */
  JOIN,

  /**
   * A client sends a new message to the room.
   */
  MESSAGE,

  /**
   * A client leaves the room; the room's persisted history is preserved for the remaining
   * players (CHAT-03). History is removed only by explicit room closure / retention.
   */
  LEAVE
}
