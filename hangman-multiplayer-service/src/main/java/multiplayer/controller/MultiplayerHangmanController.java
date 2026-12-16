package multiplayer.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.client.RestTemplate;

import multiplayer.dto.GameRoomDto;
import multiplayer.dto.GameRoomInfoDto;
import multiplayer.dto.GameRoomResultsDto;
import multiplayer.dto.GameRoomTryDto;
import multiplayer.dto.LobbyDto;
import multiplayer.util.HangmanServiceException;

@Controller
public class MultiplayerHangmanController {

	@Autowired
	private SimpMessagingTemplate simpMessagingTemplate;
	
	@Autowired
	private RestTemplate restTemplate;
	
	@MessageMapping("/message/hangman/{gameRoomId}")
	@SendTo("/hangman/{gameRoomId}")
	public GameRoomResultsDto receiveHangmanTry(@DestinationVariable String gameRoomId, @Payload GameRoomTryDto message) {
		
		if(message.getMessage() == null) {
			return new GameRoomResultsDto();
		}
		
		GameRoomInfoDto room = null;
		
		try {
			room = this.restTemplate
					.getForEntity("http://localhost:8082/api/v1/multiplayer/hangman/{gameRoomId}", GameRoomInfoDto.class, gameRoomId).getBody();
		} catch (Exception e) {
			throw new HangmanServiceException(e.getMessage());
		}
		
		GameRoomDto gameRoomDto = new GameRoomDto();
		gameRoomDto.setGameRoomInfoDto(room);
		gameRoomDto.setGameRoomTryDto(message);
		
		GameRoomResultsDto resultsDto = null;
		
		try {
			resultsDto = this.restTemplate
					.postForEntity("http://localhost:8082/api/v1/multiplayer/hangman/check/game", gameRoomDto, GameRoomResultsDto.class).getBody();
		} catch (Exception e) {
			throw new HangmanServiceException(e.getMessage());
		}
		


		return resultsDto;
	}
	
	@MessageMapping("/message/hangman/lobby/{gameRoomId}")
	@SendTo("/hangman/public/lobby/{gameRoomId}")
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
