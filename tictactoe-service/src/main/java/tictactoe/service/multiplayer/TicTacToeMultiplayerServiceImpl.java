package tictactoe.service.multiplayer;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import lombok.AllArgsConstructor;
import tictactoe.dto.TicTacToeDto;
import tictactoe.dto.TicTacToeResultDto;
import tictactoe.dto.User;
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
		
		tictactoe.setSenderId(message.getSenderId());
		tictactoe.setSquares(message.getSquares());
		
		String senderId = message.getSenderId();
		String firstUserId = room.getFirstUser();
		String secondUserId = room.getSecondUser();
		
		// P0 fix: validate the move BEFORE mutating anything. The old code threw
		// NoSuchElementException (500) for non-members, NPEd on null slots, and
		// NumberFormatException/IndexOutOfBounds (500) on malformed messages -
		// and let any caller move in any room whose id they could guess.
		if (!isRoomPlayer(firstUserId, senderId) && !isRoomPlayer(secondUserId, senderId)) {
			tictactoe.setTryAgain(true); // not a member of this room - move rejected
			return tictactoe;
		}
		
		if (firstUserId == null || secondUserId == null) {
			tictactoe.setTryAgain(true); // room not full yet - move rejected
			return tictactoe;
		}
		
		List<String> squares = message.getSquares();
		String rawSquare = message.getMessage();
		
		if (squares == null || squares.size() != 9 || rawSquare == null || !rawSquare.trim().matches("\\d")) {
			tictactoe.setTryAgain(true); // malformed board or move - move rejected
			return tictactoe;
		}
		
		int squareIndex = Integer.parseInt(rawSquare.trim());
		
		if (squareIndex < 0 || squareIndex > 8) {
			tictactoe.setTryAgain(true); // out-of-range square - move rejected
			return tictactoe;
		}
		
		boolean isFirstResponder = senderId.equalsIgnoreCase(firstUserId);
		String competitorId = isFirstResponder ? secondUserId : firstUserId;
		
		if (squares.get(squareIndex) == null) {
			squares.set(squareIndex, isFirstResponder ? "X" : "O");
			tictactoe.setTryAgain(false);
		}else {
			tictactoe.setTryAgain(true); // square already occupied
		}
		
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
				this.gameRoomService.updateGameRoom(room.getGameRoomId(), winnerUser.getUsername());
			}
		}
		
		if(tictactoe.isDraw()) {
			this.gameRoomService.updateGameRoom(room.getGameRoomId(), null);
		}
		
		return tictactoe;
	}
	
	private boolean isRoomPlayer(String playerId, String senderId) {
		return playerId != null && playerId.equalsIgnoreCase(senderId);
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