package multiplayer.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;
import org.springframework.web.client.RestTemplate;

import multiplayer.dto.LobbyDto;
import multiplayer.dto.TicTacToeDto;
import multiplayer.dto.TicTacToeResultDto;
import multiplayer.dto.TicTacToeTryDto;
import multiplayer.model.TicTacToeGameRoom;
import multiplayer.util.TicTacToeServiceException;

@Controller
public class MultiplayerTicTacToeController {
	
	@Autowired
	private RestTemplate restTemplate;
	
	@MessageMapping("/message/tictactoe/{gameRoomId}")
	@SendTo("/tictactoe/{gameRoomId}")
	public TicTacToeResultDto receiveHangmanTry(@DestinationVariable String gameRoomId, @Payload TicTacToeDto message) {
		
		TicTacToeGameRoom room = null;
		
		try {
			room = restTemplate.getForObject("http://localhost:8083/api/v1/multiplayer/tictactoe/{gameRoomId}", TicTacToeGameRoom.class, gameRoomId);
		} catch (Exception e) {
			throw new TicTacToeServiceException(e.getMessage());
		}

		TicTacToeResultDto resultsDto = new TicTacToeResultDto();
		
		if(message.getMessage() == null) {
					
			resultsDto.setSenderId(room.getFirstUser());
			return  resultsDto;
		}
		
		TicTacToeTryDto tryDto = new TicTacToeTryDto();
		tryDto.setRoom(room);
		tryDto.setMessage(message);
		
		try {
			resultsDto = 
					restTemplate.postForEntity("http://localhost:8083/api/v1/multiplayer/tictactoe/checkgame", tryDto, TicTacToeResultDto.class).getBody();
		} catch (Exception e) {
			throw new TicTacToeServiceException(e.getMessage());
		}
		
		return resultsDto;
	}
	
	@MessageMapping("/message/tictactoe/lobby/{gameRoomId}")
	@SendTo("/tictactoe/public/lobby/{gameRoomId}")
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
