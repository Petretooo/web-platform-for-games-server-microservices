package chat.repository;

import chat.model.Message;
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
   * Deletes the persisted history of the room; a LEAVE event must clean up the room's messages.
   *
   * @param roomId id of the game room whose history is deleted
   */
  void deleteByRoomId(String roomId);
}
