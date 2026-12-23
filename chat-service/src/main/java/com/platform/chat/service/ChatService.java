package com.platform.chat.service;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Chat operations for a game room: the status-event dispatch behind the room's STOMP topic, plus
 * the persisted-history operations behind it.
 */
public interface ChatService {

  /**
   * Handles one chat room status event for the room: a MESSAGE event persists the new message and
   * returns it for broadcast, a JOIN event returns the room's latest bounded page of history as
   * catch-up (CHAT-04: history is paged, never unbounded), and a LEAVE event broadcasts an empty
   * discussion without deleting the room's persisted history (CHAT-03: a participant leaving is
   * not a room closure).
   *
   * @param roomId id of the game room the event belongs to
   * @param message the chat message carrying the status event
   * @return the discussion to broadcast to the room's subscribers, or null when the status is
   *     null and nothing should be broadcast
   */
  MessageDiscussion handleMessage(String roomId, Message message);

  /**
   * Returns one page of the room's persisted history, oldest first. Pages are 0-based and the
   * page size is bounded (CHAT-04); ordering is by timestamp ascending with the message id as
   * the deterministic tie-break.
   *
   * @param roomId id of the game room
   * @param page the 0-based page number
   * @param size the page size, clamped to {@link ChatServiceImpl#MAX_PAGE_SIZE}
   * @return the requested page of the room's messages, oldest first
   */
  Page<Message> getMessagesPage(String roomId, int page, int size);

  /**
   * Returns the most recent {@code size} messages of the room, oldest first within the page —
   * the bounded catch-up a JOIN event broadcasts (CHAT-04).
   *
   * @param roomId id of the game room
   * @param size the maximum number of messages to return
   * @return the latest messages of the room, oldest first
   */
  List<Message> getLatestMessages(String roomId, int size);

  /**
   * Persists the message and returns the stored dto (including its id and timestamp) so the
   * controller can broadcast only the new message.
   *
   * @param roomId id of the game room the message belongs to
   * @param message the chat message to persist
   * @return the stored message dto, including its id and send time
   */
  Message addMessage(String roomId, Message message);

  /**
   * Deletes the persisted history of the room. Explicit room-closure / retention cleanup only:
   * never invoked for a participant LEAVE event (CHAT-03).
   *
   * @param roomId id of the game room whose history is deleted
   */
  void deleteMessagesByRoomId(String roomId);
}
