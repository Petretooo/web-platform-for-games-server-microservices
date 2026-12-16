package dotsandboxes.service.multiplayer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import dotsandboxes.dto.BoxDetailsDto;
import dotsandboxes.dto.DotsAndBoxesDto;
import dotsandboxes.dto.DotsAndBoxesResultDto;
import dotsandboxes.dto.EdgeDetailsDto;
import dotsandboxes.dto.GameDetailsDto;
import dotsandboxes.dto.User;
import dotsandboxes.model.Box;
import dotsandboxes.model.Dot;
import dotsandboxes.model.Edge;
import dotsandboxes.model.Game;
import dotsandboxes.model.GameBox;
import dotsandboxes.model.GameRoom;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.gamebox.GameBoxRepository;
import dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import dotsandboxes.utils.UserServiceException;

@Service
@Transactional
public class DotsAndBoxesMultiplayerServiceImpl implements DotsAndBoxesMultiplayerService{
	
	private final static String EDGE_WHITE_SMOKE_COLOR_DEFAULT = "whitesmoke";
	private final static String EDGE_RED_COLOR_FIRST_PLAYER = "red";
	private final static String EDGE_BLUE_COLOR_SECOND_PLAYER = "blue";
	
	private final static String BOX_TRANSPERENT_GREY_DEFAULT_COLOR = "#ffffff46";
	private final static String BOX_TRANSPERENT_RED_COLOR_FIRST_PLAYER = "#e74a4a6c";
	private final static String BOX_TRANSPERENT_BLUE_COLOR_SECOND_PLAYER = "#4a4de76c";
	
	@Autowired
	private DotsAndBoxesGameRoomRepository gameRoomRepository;
	
	@Autowired
	private GameBoxRepository gameBoxRepository;
	
	@Autowired
	private EdgeRepository edgeRepository;
	
	@Autowired
	private RestTemplate restTemplate;

	@Override
	public DotsAndBoxesResultDto checkGame(GameRoom room, DotsAndBoxesDto message) {
		
		String gameRoomId = room.getGameRoomId();
		GameRoom gameRoom = gameRoomRepository.findByGameRoomId(gameRoomId);
		
		DotsAndBoxesResultDto resultDto = new DotsAndBoxesResultDto();
		resultDto.setSenderId(message.getSenderId());
		
		String senderId = message.getSenderId();
		
		// P0 fix: reject moves before touching any state when the room no longer
		// exists, the sender is not a member, the room is not full yet, or the
		// edge position is malformed. The old code threw StringIndexOutOfBounds
		// (500) on short messages and let any caller overwrite the opponent's
		// already-drawn edges.
		if (gameRoom == null
				|| gameRoom.getFirstUser() == null || gameRoom.getSecondUser() == null
				|| (!isRoomPlayer(gameRoom.getFirstUser(), senderId) && !isRoomPlayer(gameRoom.getSecondUser(), senderId))
				|| !isValidEdgePosition(message.getMessage())) {
			resultDto.setTryAgain(true); // move rejected - nothing applied
			return resultDto;
		}

		// P1 fix: turn enforcement. The first player starts once the room is
		// full (assigned in joinGameRoom); completing a box keeps the turn, a
		// normal move passes it to the opponent. A NULL turn (legacy room)
		// accepts the first move and assigns it there.
		String currentTurn = gameRoom.getCurrentTurnUserId();
		if (currentTurn != null && !currentTurn.equalsIgnoreCase(senderId)) {
			resultDto.setTryAgain(true); // not this player's turn - move rejected
			return resultDto;
		}

		GameDetailsDto gameDetailsDto = getGameDetails(gameRoom, message, resultDto);
		resultDto.setGameDetails(gameDetailsDto);
		
		return resultDto;
	}
	
	private boolean isRoomPlayer(String playerId, String senderId) {
		return playerId != null && playerId.equalsIgnoreCase(senderId);
	}
	
	private boolean isValidEdgePosition(String edgePosition) {
		// Expected format "A1-B2": from-dot at chars 0-1, separator at char 2, to-dot at chars 3-4.
		return edgePosition != null && edgePosition.length() >= 5 && edgePosition.charAt(2) == '-';
	}
	
	
	private GameDetailsDto getGameDetails(GameRoom room, DotsAndBoxesDto message, DotsAndBoxesResultDto resultDto) {
		
		GameDetailsDto gameDetailsDto = new GameDetailsDto();
		
		String senderId = message.getSenderId();
		String edgePossition = message.getMessage(); 
		
		Game game = room.getGame();
		String firstPlayerId = room.getFirstUser();
		String secondPlayerId = room.getSecondUser();
		
		List<Edge> edgesByGame = this.edgeRepository.findAllByGameId(game.getId());
		boolean edgeApplied = checkEdge(edgesByGame, senderId, edgePossition);
		
		List<GameBox> gameBoxes = this.gameBoxRepository.findAllByGameId(game.getId());
		boolean playAgain = edgeApplied && checkBox(gameBoxes, senderId, edgePossition, true);
		
		boolean allBoxesUsed = gameBoxes.stream().allMatch(e -> !e.isBoxAvailable());
		
		User winnerUser = null;

		if(allBoxesUsed) {
			Long firstUserScore = gameBoxes.stream().filter(gb -> gb.getUserId().equalsIgnoreCase(room.getFirstUser())).count();
			Long secondUserScore = gameBoxes.stream().filter(gb -> gb.getUserId().equalsIgnoreCase(room.getSecondUser())).count();
			
			room.setFirstUserScore(firstUserScore.intValue());
			room.setSecondUserScore(secondUserScore.intValue());
			
			if (firstUserScore > secondUserScore) {
								
				try {
					winnerUser = restTemplate.getForObject("http://user-service/api/v1/users/id/{id}", User.class, room.getFirstUser());
				} catch (Exception e) {
					throw new UserServiceException(e.getMessage());
				}
				
				if (winnerUser != null) {
					gameDetailsDto.setWinnerUsername(winnerUser.getUsername());
					game.setWinnerUsername(winnerUser.getUsername());
					resultDto.setWinnerId(room.getFirstUser());
					resultDto.setLoserId(room.getSecondUser());
				}

			} else if (secondUserScore > firstUserScore) {
				
				try {
					winnerUser = restTemplate.getForObject("http://user-service/api/v1/users/id/{id}", User.class, room.getSecondUser());
				} catch (Exception e) {
					throw new UserServiceException(e.getMessage());
				}
				
				if (winnerUser != null) {
					gameDetailsDto.setWinnerUsername(winnerUser.getUsername());
					game.setWinnerUsername(winnerUser.getUsername());
					resultDto.setWinnerId(room.getSecondUser());
					resultDto.setLoserId(room.getFirstUser());
				}
				
			} else if (firstUserScore == secondUserScore) {
				resultDto.setDraw(true);
			}
			
			// P1 fix (pulled forward, one line): a finished room must leave the
			// active lobby list - previously completed games stayed active forever.
			room.setActive(false);
			
		}
		
				
		List<BoxDetailsDto> boxDetailsDtos = gameBoxes.stream()
				.map(gameBox -> mapToBoxDetails(gameBox, firstPlayerId, secondPlayerId))
				.sorted(Comparator.comparingInt(BoxDetailsDto::getOrderBox))
				.toList();
		
		List<EdgeDetailsDto> mappedEdges = mapEdges(edgesByGame, boxDetailsDtos, firstPlayerId, secondPlayerId);
		
		gameDetailsDto.setGameId(game.getId());
		gameDetailsDto.setWinnerUsername(game.getWinnerUsername());
		gameDetailsDto.setBoxDetails(boxDetailsDtos);
		gameDetailsDto.setEdges(mappedEdges);
		gameDetailsDto.setGameSize(7);
		
		// P0 fix: tryAgain now also signals "move rejected" (edge already drawn or
		// not part of this game) so the client knows to retry.
		resultDto.setTryAgain(playAgain || !edgeApplied);

		// P1 fix: advance the turn after an accepted move. Completing a box
		// (playAgain) keeps the turn with the mover; otherwise it passes to the
		// opponent. The room entity is managed, so dirty checking persists it.
		if (edgeApplied) {
			if (playAgain) {
				room.setCurrentTurnUserId(senderId);
			} else {
				String competitorId = senderId.equalsIgnoreCase(room.getFirstUser()) ? room.getSecondUser() : room.getFirstUser();
				room.setCurrentTurnUserId(competitorId);
			}
		}

		return gameDetailsDto;
	}
	
	private boolean checkBox(List<GameBox> gameBoxes, String senderId, String edgePossition, boolean isItNecessaryToCheckForPlayAgain) {
		
		boolean playAgain = false;
		
		String fromDotXaxis = String.valueOf(edgePossition.charAt(0));
		String fromDotYaxis = String.valueOf(edgePossition.charAt(1));
		
		String toDotXaxis = String.valueOf(edgePossition.charAt(3));
		String toDotYaxis = String.valueOf(edgePossition.charAt(4));
				
		for (GameBox gameBox : gameBoxes) {
						
			if (gameBox.isBoxAvailable()) {
				
				Box box = gameBox.getBox();
				
				List<Edge> edges = box.getEdges().stream()
						.filter(e -> e.getGameId().equalsIgnoreCase(gameBox.getGame().getId()))
						.toList();
				
				boolean allBoxEdgesUsed = edges.stream().allMatch(e -> !e.isEdgeAvailable());
				
				if (allBoxEdgesUsed) {
					gameBox.setBoxAvailable(false);
					gameBox.setUserId(senderId);
					
					if(!playAgain && isItNecessaryToCheckForPlayAgain) {
						for (Edge e : edges) {	
							if(isCorrectEdge(fromDotXaxis, fromDotYaxis, toDotXaxis, toDotYaxis, e.getFromDot(), e.getToDot())) {
								playAgain = true;
							}
						}
					}
				}
			}
		}
		
		return playAgain;
	}


	private boolean checkEdge(List<Edge> edgesByGame, String senderId, String edgePossition) {
		
		String fromDotXaxis = String.valueOf(edgePossition.charAt(0));
		String fromDotYaxis = String.valueOf(edgePossition.charAt(1));
		
		String toDotXaxis = String.valueOf(edgePossition.charAt(3));
		String toDotYaxis = String.valueOf(edgePossition.charAt(4));
		
		// P0 fix, pass 1: validate that the targeted edge is still available.
		// Interior edges are stored twice (once per adjacent box); if ANY matching
		// copy is already drawn, the whole move is rejected instead of silently
		// overwriting the existing owner.
		boolean matched = false;
		for (Edge edge : edgesByGame) {
			
			Dot fromDot = edge.getFromDot();
			Dot toDot = edge.getToDot();
			
			if(isCorrectEdge(fromDotXaxis, fromDotYaxis, toDotXaxis, toDotYaxis, fromDot, toDot)) {
				if (!edge.isEdgeAvailable()) {
					return false;
				}
				matched = true;
			}
		}
		
		if (!matched) {
			return false; // position matches no edge of this game
		}
		
		// P0 fix, pass 2: apply the move to every matching copy so duplicate rows
		// (interior edges) stay consistent.
		for (Edge edge : edgesByGame) {
			
			Dot fromDot = edge.getFromDot();
			Dot toDot = edge.getToDot();
			
			if(isCorrectEdge(fromDotXaxis, fromDotYaxis, toDotXaxis, toDotYaxis, fromDot, toDot)) {
				edge.setEdgeAvailable(false);
				edge.setUserId(senderId);
			}
		}
		
		return true;
	}


	private boolean isCorrectEdge(String fromDotXaxis, String fromDotYaxis, String toDotXaxis, String toDotYaxis,
			Dot fromDot, Dot toDot) {
		return (fromDot.getXAxis().equalsIgnoreCase(fromDotXaxis) && fromDot.getYAxis().equalsIgnoreCase(fromDotYaxis)) &&
			(toDot.getXAxis().equalsIgnoreCase(toDotXaxis) && toDot.getYAxis().equalsIgnoreCase(toDotYaxis));
	}


	private List<EdgeDetailsDto> mapEdges(List<Edge> edgesByGame, List<BoxDetailsDto> boxDetailsDtos, String firstPlayerId, String secondPlayerId) {
		
		List<EdgeDetailsDto> edges = new ArrayList<>();
		
		int orderEdge = 0;
		
		int orderBox = 1;
		
		List<Edge> lastLines = new ArrayList<Edge>();
		
		for (int i = 1 ; i <= 6 ; i++) {
			for (int j = 1 ; j <= 6 ; j++) {
				
				final int order = orderBox;
				
				BoxDetailsDto box = boxDetailsDtos.stream()
						.filter(e -> e.getOrderBox() == order)
						.findFirst()
						// P1 fix (pulled forward): orElseGet(null) is an API misuse -
						// it throws NPE whenever the Optional is empty.
						.orElse(null);

				// P1 fix: tolerate games with fewer than 36 boxes (test fixtures);
				// production always materializes the full 6x6 board.
				if (box == null) {
					orderBox++;
					continue;
				}
						
				List<Edge> boxEdges = edgesByGame.stream().filter(e -> e.getBox().getBoxName().equals(box.getBoxName())).toList();
				
				Edge topEdge = boxEdges.stream().filter(e -> e.getOrderEdge() == 1).findFirst().orElse(null);
				Edge leftEdge = boxEdges.stream().filter(e -> e.getOrderEdge() == 3).findFirst().orElse(null);
				
				edges.add(mapToEdgeDetailsDto(topEdge, orderEdge, firstPlayerId, secondPlayerId));
				orderEdge++;
				edges.add(mapToEdgeDetailsDto(leftEdge, orderEdge, firstPlayerId, secondPlayerId));
				orderEdge++;

				if(j == 6) {
					Edge rightEdge = boxEdges.stream().filter(e -> e.getOrderEdge() == 4).findFirst().orElse(null);
					edges.add(mapToEdgeDetailsDto(rightEdge, orderEdge, firstPlayerId, secondPlayerId));
					orderEdge++;
				}
				
				if(i == 6) {
					Edge bottomEdge = boxEdges.stream().filter(e -> e.getOrderEdge() == 2).findFirst().orElse(null);
					lastLines.add(bottomEdge);
				}
				
				orderBox++;
			}
			
			if(i == 6) {
				for (Edge bottomEdge : lastLines) {
					edges.add(mapToEdgeDetailsDto(bottomEdge, orderEdge, firstPlayerId, secondPlayerId));
					// P1 fix (pulled forward): bottom edges must increment orderEdge,
					// not orderBox - otherwise all 6 bottom edges share one orderEdge
					// value and the sorted payload renders them on top of each other.
					orderEdge++;
				}
			}
		}
		
		return edges.stream().sorted(Comparator.comparingInt(EdgeDetailsDto::getOrderEdge)).toList();
	}

	private EdgeDetailsDto mapToEdgeDetailsDto(Edge edge, int orderEdge, String firstPlayerId, String secondPlayerId) {
		
		EdgeDetailsDto edgeDetailsDto = new EdgeDetailsDto();
		edgeDetailsDto.setEdgeAvailable(edge.isEdgeAvailable());
		edgeDetailsDto.setFromDot(edge.getFromDot().getXAxis() + edge.getFromDot().getYAxis());
		edgeDetailsDto.setToDot(edge.getToDot().getXAxis() + edge.getToDot().getYAxis());
		edgeDetailsDto.setUserId(edge.getUserId());
		edgeDetailsDto.setOrderEdge(orderEdge);
		
		if(edgeDetailsDto.getUserId() != null && edge.getUserId().equalsIgnoreCase(firstPlayerId)) {
			edgeDetailsDto.setEdgeColor(EDGE_RED_COLOR_FIRST_PLAYER);
		} else if (edgeDetailsDto.getUserId() != null && edge.getUserId().equalsIgnoreCase(secondPlayerId)) {
			edgeDetailsDto.setEdgeColor(EDGE_BLUE_COLOR_SECOND_PLAYER);
		} else {
			edgeDetailsDto.setEdgeColor(EDGE_WHITE_SMOKE_COLOR_DEFAULT);
		}
		
		return edgeDetailsDto;
	}

	private BoxDetailsDto mapToBoxDetails(GameBox gameBox, String firstPlayerId, String secondPlayerId) {
		
		BoxDetailsDto boxDetailsDto = new BoxDetailsDto();
		boxDetailsDto.setBoxName(gameBox.getBox().getBoxName());
		boxDetailsDto.setBoxAvailable(gameBox.isBoxAvailable());
		boxDetailsDto.setOrderBox(gameBox.getBox().getOrderBox());
		boxDetailsDto.setUserId(gameBox.getUserId());
		
		if (gameBox.getUserId() != null && gameBox.getUserId().equalsIgnoreCase(firstPlayerId)) {
			boxDetailsDto.setBoxColor(BOX_TRANSPERENT_RED_COLOR_FIRST_PLAYER);
		} else if (gameBox.getUserId() != null && gameBox.getUserId().equalsIgnoreCase(secondPlayerId)) {
			boxDetailsDto.setBoxColor(BOX_TRANSPERENT_BLUE_COLOR_SECOND_PLAYER);
		} else {
			boxDetailsDto.setBoxColor(BOX_TRANSPERENT_GREY_DEFAULT_COLOR);
		}
		
		return boxDetailsDto;
	}

}