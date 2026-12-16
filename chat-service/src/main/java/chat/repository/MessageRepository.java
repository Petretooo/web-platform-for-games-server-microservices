package chat.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import chat.model.Message;

public interface MessageRepository extends MongoRepository<Message, String>{

	// P1: deterministic chronological order for history catch-up.
	public List<Message> findAllByRoomIdOrderByTimestampAsc(String roomId);

	// P1: LEAVE must actually clean up the persisted history of a room.
	public void deleteByRoomId(String roomId);

}