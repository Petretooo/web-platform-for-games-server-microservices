package com.platform.chat.repository;

import com.platform.chat.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB repository of the persisted room chat histories.
 */
public interface MessageRepository extends MongoRepository<Message, String> {

  /**
   * Returns one page of the room's persisted messages. Callers sort by timestamp ascending with
   * the document id as the deterministic tie-break (CHAT-04): messages sharing a timestamp keep
   * their insertion order, since MongoDB ObjectIds are time-ordered.
   *
   * @param roomId id of the game room
   * @param pageable the page request, carrying the timestamp/id sort
   * @return the requested page of the room's messages
   */
  Page<Message> findAllByRoomId(String roomId, Pageable pageable);

  /**
   * Counts the persisted messages of the room, so callers can address the last page.
   *
   * @param roomId id of the game room
   * @return the number of persisted messages of the room
   */
  long countByRoomId(String roomId);

  /**
   * Deletes the persisted history of the room. Explicit room-closure / retention cleanup only;
   * a participant LEAVE event must not delete the room's messages (CHAT-03).
   *
   * @param roomId id of the game room whose history is deleted
   */
  void deleteByRoomId(String roomId);
}
