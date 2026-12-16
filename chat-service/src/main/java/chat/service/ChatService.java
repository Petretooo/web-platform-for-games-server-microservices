package chat.service;

import java.util.List;

import chat.dto.Message;

public interface ChatService {

	public List<Message> getMessagesByGameRoom(String roomId);

	/**
	 * Persists the message and returns the stored dto (including its
	 * timestamp) so the controller can broadcast only the new message.
	 */
	public Message addMessageToGameRoomChat(String roomId, Message message);

	public void deleteChat(String roomId);
}