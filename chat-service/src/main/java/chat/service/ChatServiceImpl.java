package chat.service;

import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import chat.dto.Message;
import chat.repository.MessageRepository;

@Service
public class ChatServiceImpl implements ChatService{

	@Autowired
	private MessageRepository messageRepository;

	// P1: removed the dead in-memory 'chat' map - MongoDB is the single source
	// of truth (the map was never read, and its @Deprecated methods were no-ops
	// as far as persistence was concerned).

	@Override
	public List<Message> getMessagesByGameRoom(String roomId) {

		List<chat.model.Message> messages = messageRepository.findAllByRoomIdOrderByTimestampAsc(roomId);

		return messages.stream()
				.map(m -> mapToResponseMessages(m))
				.toList();
	}

	@Override
	public Message addMessageToGameRoomChat(String roomId, Message message) {

		chat.model.Message m = new chat.model.Message();
		m.setRoomId(roomId);
		m.setSender(message.getSenderName());
		m.setRecipient(message.getReceiverName());
		m.setMessage(message.getMessage());
		// P1: persist the send time instead of dropping the dto's 'date'.
		m.setTimestamp(Instant.now());

		messageRepository.save(m);

		return mapToResponseMessages(m);
	}

	@Override
	public void deleteChat(String roomId) {
		// P1: LEAVE now really deletes the room's persisted history;
		// the old implementation only removed from the unused in-memory map.
		messageRepository.deleteByRoomId(roomId);
	}

	private Message mapToResponseMessages(chat.model.Message message) {

		Message responseMessage = new Message();
		responseMessage.setMessage(message.getMessage());
		responseMessage.setSenderName(message.getSender());
		responseMessage.setReceiverName(message.getRecipient());
		responseMessage.setDate(message.getTimestamp() == null ? null : message.getTimestamp().toString());

		return responseMessage;
	}

}