package com.platform.chat.repository;

import com.platform.chat.model.Message;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * MongoDB repository of the persisted room chat histories.
 */
public interface MessageRepository extends MongoRepository<Message, String> {

  /**
   * Returns the persisted messages of the room, oldest first, for deterministic history
   * catch-up.
   *
   * @param roomId id of the game room
   * @return the room's messages ordered by timestamp ascending
   */
  List<Message> findAllByRoomIdOrderByTimestampAsc(String roomId);

  /**
   * Deletes the persisted history of the room. Explicit room-closure / retention cleanup only;
   * a participant LEAVE event must not delete the room's messages (CHAT-03).
   *
   * @param roomId id of the game room whose history is deleted
   */
  void deleteByRoomId(String roomId);
}
