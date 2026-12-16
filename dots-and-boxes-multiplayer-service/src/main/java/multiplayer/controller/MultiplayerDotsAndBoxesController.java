package multiplayer.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;
import org.springframework.web.client.RestTemplate;

import multiplayer.dto.DotsAndBoxesDto;
import multiplayer.dto.DotsAndBoxesResultDto;
import multiplayer.dto.DotsAndBoxesTryDto;
import multiplayer.dto.LobbyDto;
import multiplayer.model.GameRoom;
import multiplayer.util.DotsAndBoxesServiceException;

@Controller
public class MultiplayerDotsAndBoxesController {
	
	@Autowired
	private RestTemplate restTemplate;
	
	@MessageMapping("/message/dotsandboxes/{gameRoomId}")
	@SendTo("/dotsandboxes/{gameRoomId}")
	public DotsAndBoxesResultDto receiveHangmanTry(@DestinationVariable String gameRoomId, @Payload DotsAndBoxesDto message) {
		
		GameRoom room = null;
				
		
		try {
			room = 
					restTemplate.getForObject("http://localhost:8089/api/v1/multiplayer/dotsandboxes/{gameRoomId}", GameRoom.class, gameRoomId);
		} catch (Exception e) {
			throw new DotsAndBoxesServiceException(e.getMessage());
		}

		DotsAndBoxesResultDto resultsDto = new DotsAndBoxesResultDto();
		
		if(message.getMessage() == null) {
					
			resultsDto.setSenderId(room.getFirstUser());
			return  resultsDto;
		}
		
		DotsAndBoxesTryDto tryDto = new DotsAndBoxesTryDto();
		tryDto.setRoom(room);
		tryDto.setMessage(message);
		
		try {
			resultsDto = 
					restTemplate.postForEntity("http://localhost:8089/api/v1/multiplayer/dotsandboxes/checkgame", tryDto, DotsAndBoxesResultDto.class).getBody();
		} catch (Exception e) {
			throw new DotsAndBoxesServiceException(e.getMessage());
		}
		
		return resultsDto;
	}
	
	@MessageMapping("/message/dotsandboxes/lobby/{gameRoomId}")
	@SendTo("/dotsandboxes/public/lobby/{gameRoomId}")
	public LobbyDto lobby(@DestinationVariable String gameRoomId, @Payload LobbyDto message) {

		// P1 fix: the old READY branch compared getFirstUserUsername() to ITSELF
		// (always true -> firstUserStatus overwritten by whoever sent READY) and
		// compared a status against a username; a null senderStatus NPEd. Slot
		// assignment is now keyed on the sender's identity, and the constants
		// lead every equalsIgnoreCase call so nulls cannot throw.
		String senderStatus = message.getSenderStatus();
		String senderUsername = message.getSenderUsername();

		if("JOIN".equalsIgnoreCase(senderStatus)) {
			if(senderUsername == null) {
				return message;
			}
			if(senderUsername.equalsIgnoreCase(message.getFirstUserUsername())) {
				// re-join (e.g. reconnect): refresh the sender's own slot status
				message.setFirstUserStatus(senderStatus);
			} else if(senderUsername.equalsIgnoreCase(message.getSecondUserUsername())) {
				message.setSecondUserStatus(senderStatus);
			} else if(message.getFirstUserUsername() == null || message.getFirstUserUsername().isBlank()) {
				message.setFirstUserUsername(senderUsername);
				message.setFirstUserStatus(senderStatus);
			} else if(message.getSecondUserUsername() == null || message.getSecondUserUsername().isBlank()) {
				message.setSecondUserUsername(senderUsername);
				message.setSecondUserStatus(senderStatus);
			}
			// room already full: the join is ignored
		} else if("READY".equalsIgnoreCase(senderStatus)) {
			if(senderUsername == null) {
				return message;
			}
			if(senderUsername.equalsIgnoreCase(message.getFirstUserUsername())) {
				message.setFirstUserStatus(senderStatus);
			} else if(senderUsername.equalsIgnoreCase(message.getSecondUserUsername())) {
				message.setSecondUserStatus(senderStatus);
			}
			// a sender occupying no slot cannot mark readiness
		}

		return message;
	}

}
