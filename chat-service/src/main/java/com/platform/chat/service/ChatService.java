package com.platform.chat.service;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import java.util.List;

/**
 * Chat operations for a game room: the status-event dispatch behind the room's STOMP topic, plus
 * the persisted-history operations behind it.
 */
public interface ChatService {

  /**
   * Handles one chat room status event for the room: a MESSAGE event persists the new message and
   * returns it for broadcast, a JOIN event returns the room's full history as catch-up, and a
   * LEAVE event broadcasts an empty discussion without deleting the room's persisted history
   * (CHAT-03: a participant leaving is not a room closure).
   *
   * @param roomId id of the game room the event belongs to
   * @param message the chat message carrying the status event
   * @return the discussion to broadcast to the room's subscribers, or null when the status is
   *     null and nothing should be broadcast
   */
  MessageDiscussion handleChatMessage(String roomId, Message message);

  /**
   * Returns the persisted history of the room, oldest first.
   *
   * @param roomId id of the game room
   * @return the room's messages, oldest first
   */
  List<Message> getMessagesByGameRoom(String roomId);

  /**
   * Persists the message and returns the stored dto (including its timestamp) so the controller
   * can broadcast only the new message.
   *
   * @param roomId id of the game room the message belongs to
   * @param message the chat message to persist
   * @return the stored message dto, including its send time
   */
  Message addMessageToGameRoomChat(String roomId, Message message);

  /**
   * Deletes the persisted history of the room. Explicit room-closure / retention cleanup only:
   * never invoked for a participant LEAVE event (CHAT-03).
   *
   * @param roomId id of the game room whose history is deleted
   */
  void deleteChat(String roomId);
}
