package tictactoe.service.multiplayer;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import lombok.AllArgsConstructor;
import tictactoe.dto.TicTacToeDto;
import tictactoe.dto.TicTacToeResultDto;
import tictactoe.dto.User;
import tictactoe.model.TicTacToeGame;
import tictactoe.model.TicTacToeGameRoom;
import tictactoe.service.gameroom.TicTacToeGameRoomService;
import tictactoe.utils.UserServiceException;

@Service
@AllArgsConstructor
@Transactional
public class TicTacToeMultiplayerServiceImpl implements TicTacToeMultiplayerService{
	
	static int[][] winnerGames = { 
			{ 0, 1, 2 },
			{ 3, 4, 5 },
			{ 6, 7, 8 },
			{ 0, 3, 6 },
			{ 1, 4, 7 },
			{ 2, 5, 8 },
			{ 0, 4, 8 },
			{ 2, 4, 6 }
			
	};

	@Autowired
	private TicTacToeGameRoomService gameRoomService;
	
	@Autowired
	private RestTemplate restTemplate;
	
	@Override
	public TicTacToeResultDto checkGame(TicTacToeGameRoom room, TicTacToeDto message) {
		
		TicTacToeResultDto tictactoe = new TicTacToeResultDto();
		
		String senderId = message == null ? null : message.getSenderId();
		tictactoe.setSenderId(senderId);
		
		// P1 fix: the room AND its board are re-read from the database. The
		// client-relayed room object is only used to identify which room to
		// load - players, symbols and board state can no longer be tampered
		// with via the payload. (The relay could not round-trip the game
		// anyway: TicTacToeGameRoom.game is @JsonIgnore.)
		TicTacToeGameRoom persistedRoom = room == null ? null : gameRoomService.getGameRoom(room.getGameRoomId());
		
		if (persistedRoom == null || message == null) {
			tictactoe.setTryAgain(true); // unknown room or empty payload - move rejected
			return tictactoe;
		}
		
		String firstUserId = persistedRoom.getFirstUser();
		String secondUserId = persistedRoom.getSecondUser();
		
		// P0 guards: membership + room must be full.
		if (!isRoomPlayer(firstUserId, senderId) && !isRoomPlayer(secondUserId, senderId)) {
			tictactoe.setTryAgain(true); // not a member of this room - move rejected
			return tictactoe;
		}
		
		if (firstUserId == null || secondUserId == null) {
			tictactoe.setTryAgain(true); // room not full yet - move rejected
			return tictactoe;
		}
		
		TicTacToeGame game = persistedRoom.getGame();
		
		if (game == null || game.getBoard() == null || game.getBoard().length() != 9) {
			tictactoe.setTryAgain(true); // game/board unavailable - move rejected
			return tictactoe;
		}
		
		// P1 fix: turn enforcement. X (the first player, per the X/O symbols
		// assigned at room creation) always starts and turns alternate; the
		// expected player is derived from the SERVER-side board, so it cannot
		// be gamed by the client.
		long xCount = countMark(game.getBoard(), 'X');
		long oCount = countMark(game.getBoard(), 'O');
		boolean isFirstPlayer = senderId.equalsIgnoreCase(firstUserId);
		String expectedPlayerId = (xCount == oCount) ? firstUserId : secondUserId;
		
		if (!expectedPlayerId.equalsIgnoreCase(senderId)) {
			tictactoe.setTryAgain(true); // not this player's turn - move rejected
			return tictactoe;
		}
		
		// Move format: a single digit 0-8.
		String rawSquare = message.getMessage();
		
		if (rawSquare == null || !rawSquare.trim().matches("\\d")) {
			tictactoe.setTryAgain(true); // malformed move - move rejected
			return tictactoe;
		}
		
		int squareIndex = Integer.parseInt(rawSquare.trim());
		
		char[] board = game.getBoard().toCharArray();
		
		if (board[squareIndex] != '.') {
			tictactoe.setTryAgain(true); // square already taken (server-side truth)
			return tictactoe;
		}
		
		board[squareIndex] = isFirstPlayer ? 'X' : 'O';
		game.setBoard(new String(board)); // persisted via dirty checking
		
		// The response carries the authoritative board so clients render
		// server truth (and can recover state after a reconnect).
		tictactoe.setSquares(toSquares(game.getBoard()));
		tictactoe.setTryAgain(false);
		
		String competitorId = isFirstPlayer ? secondUserId : firstUserId;
		
		tictactoe = checkWinner(tictactoe, senderId, competitorId);
		
		if(tictactoe.getWinnerId() != null && tictactoe.getLoserId() != null) {
			
			User winnerUser = null;
						
			try {
				winnerUser = restTemplate.getForObject("http://user-service/api/v1/users/id/{id}", User.class, senderId);
			} catch (Exception e) {
				throw new UserServiceException(e.getMessage());
			}
			
			// P0 fix: null-guard - user-service returns an empty 200 for unknown ids.
			if (winnerUser != null) {
				this.gameRoomService.updateGameRoom(persistedRoom.getGameRoomId(), winnerUser.getUsername());
			}
		}
		
		if(tictactoe.isDraw()) {
			this.gameRoomService.updateGameRoom(persistedRoom.getGameRoomId(), null);
		}
		
		return tictactoe;
	}
	
	private boolean isRoomPlayer(String playerId, String senderId) {
		return playerId != null && playerId.equalsIgnoreCase(senderId);
	}
	
	private long countMark(String board, char mark) {
		long count = 0;
		for (char c : board.toCharArray()) {
			if (c == mark) {
				count++;
			}
		}
		return count;
	}
	
	private List<String> toSquares(String board) {
		List<String> squares = new ArrayList<>(board.length());
		for (char c : board.toCharArray()) {
			squares.add(c == '.' ? null : String.valueOf(c));
		}
		return squares;
	}
	
	TicTacToeResultDto checkWinner(TicTacToeResultDto tictactoe, String senderId, String competitorId) {
		
		List<String> board = tictactoe.getSquares();
		
		 for (int i = 0; i < winnerGames.length; i++) {
			 int[] winnerPositions = winnerGames[i];
			 if(checkLine(board, winnerPositions, 0, 1) && checkLine(board, winnerPositions, 0, 2) && checkLine(board, winnerPositions, 1, 2)) {
				 tictactoe.setWinnerId(senderId);
				 tictactoe.setLoserId(competitorId);
			 }
		 }
		 
		 if(checkDraw(board)) {
			 tictactoe.setDraw(true);
		 }
		 
		return tictactoe;
		
	}

	boolean checkLine(List<String> board, int[] winnerPositions, int firstPosition, int secondPosition) {
		return (board.get(winnerPositions[firstPosition]) != null && board.get(winnerPositions[secondPosition]) != null) && 
				(board.get(winnerPositions[firstPosition]).equalsIgnoreCase(board.get(winnerPositions[secondPosition])));
	}
	
	boolean checkDraw(List<String> board) {
		return board.stream().allMatch(x -> x != null);
	}

}