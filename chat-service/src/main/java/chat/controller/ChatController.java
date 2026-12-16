package chat.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

import chat.dto.Message;
import chat.dto.MessageDiscussion;
import chat.service.ChatService;
import chat.util.GameRoomStatus;

@Controller
public class ChatController {

	@Autowired
	private ChatService chatService;

	// P1: incremental broadcast - every MESSAGE previously re-sent the whole
	// room history to every subscriber. Now:
	//  - JOIN   -> full history (catch-up for the newcomer),
	//  - MESSAGE-> only the newly persisted message,
	//  - LEAVE  -> deletes the room's persisted history and broadcasts nothing
	//              but an empty list with LEAVE status.
	// Null/unknown statuses are ignored instead of NPE-ing on equals().
	@MessageMapping("/message/{roomId}")
	@SendTo("/chatroom/{roomId}")
	public MessageDiscussion receiveMessage(@DestinationVariable String roomId, @Payload Message message){

		GameRoomStatus status = message.getStatus();
		MessageDiscussion discussion = new MessageDiscussion();

		if (status == GameRoomStatus.MESSAGE) {
			Message saved = chatService.addMessageToGameRoomChat(roomId, message);
			discussion.setStatus(GameRoomStatus.MESSAGE);
			discussion.setMessages(List.of(saved));
		} else if (status == GameRoomStatus.JOIN) {
			discussion.setStatus(GameRoomStatus.JOIN);
			discussion.setMessages(chatService.getMessagesByGameRoom(roomId));
		} else if (status == GameRoomStatus.LEAVE) {
			chatService.deleteChat(roomId);
			discussion.setStatus(GameRoomStatus.LEAVE);
			discussion.setMessages(List.of());
		} else {
			// null or unknown status: ignore, do not broadcast.
			return null;
		}

		return discussion;
	}
}