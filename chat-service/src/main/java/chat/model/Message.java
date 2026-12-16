package chat.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Document("messages")
@Data
@AllArgsConstructor
@NoArgsConstructor
@CompoundIndexes({
	// P1: history reads are "all messages of a room, oldest first".
	@CompoundIndex(name = "room_id_timestamp_idx", def = "{'roomId': 1, 'timestamp': 1}")
})
public class Message {

	@Id
	String id;
	String roomId;
	String sender;
	String recipient;
	String message;

	// P1: timestamps are persisted now (the dto's 'date' field used to be
	// silently dropped - nothing was ever stored or returned).
	Instant timestamp;

}