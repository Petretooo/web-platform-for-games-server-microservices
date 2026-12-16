package dotsandboxes.service.gameroom;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

import jakarta.persistence.EntityNotFoundException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import dotsandboxes.dto.BoxDetailsDto;
import dotsandboxes.dto.DotsAndBoxesPlayerDto;
import dotsandboxes.dto.EdgeDetailsDto;
import dotsandboxes.dto.GameDetailsDto;
import dotsandboxes.dto.User;
import dotsandboxes.model.Edge;
import dotsandboxes.model.Game;
import dotsandboxes.model.GameBox;
import dotsandboxes.model.GameRoom;
import dotsandboxes.model.GameUser;
import dotsandboxes.model.GameUserId;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.gamebox.GameBoxRepository;
import dotsandboxes.repository.gameuser.GameUserRepository;
import dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import dotsandboxes.service.game.GameService;
import dotsandboxes.utils.GameTitle;
import dotsandboxes.utils.UserServiceException;

@Service
@Transactional
public class GameRoomServiceImpl implements GameRoomService{
	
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

	// P1 fix: explicit join-row deletion on leave (see removePlayerFromGame).
	@Autowired
	private GameUserRepository gameUserRepository;

	@Autowired
	private GameService gameService;
	
	@Autowired
	private RestTemplate restTemplate;

	@Override
	public List<GameRoom> getAllRooms() {
		return this.gameRoomRepository.findByActiveTrue();
	}

	@Override
	public GameRoom getGameRoom(String gameRoomId) {
		return this.gameRoomRepository.findByGameRoomId(gameRoomId);
	}

	@Override
	public GameRoom createTicTacToeGameRoom(String gameRoomName) {
		
		GameRoom gameRoom = new GameRoom();
		
		gameRoom.setGameRoomName(gameRoomName);
		gameRoom.setGameTitle(GameTitle.DOTSANDBOXES.name());
		gameRoom.setActive(true);
		gameRoom.setFirstUserSymbol("X");
		gameRoom.setSecondUserSymbol("O");
		
		Game game = this.gameService.createGame();
		gameRoom.setGame(game);
			
		this.gameRoomRepository.save(gameRoom);
		return gameRoom;
	}

	@Override
	public void deleteGameRoom(String gameRoomId) {
		this.gameRoomRepository.deleteById(gameRoomId);
	}

	@Override
	public void joinGameRoom(DotsAndBoxesPlayerDto roomPlayerDto) {
		
		GameRoom gameRoom = getGameRoom(roomPlayerDto.getGameRoomId());
		
		User user = null;
		
		try {
			user = restTemplate.getForObject("http://user-service/api/v1/users/id/{id}", User.class, roomPlayerDto.getUserId());
		} catch (Exception e) {
			throw new UserServiceException(e.getMessage());
		}
		
		List<String> users = Arrays.asList(gameRoom.getFirstUser(), gameRoom.getSecondUser());
		
		for (String currentUser : users) {
			if(currentUser != null && currentUser.equalsIgnoreCase(user.getUserId())) {
				return;
			}
		}
		
		Game game = gameRoom.getGame();
		
		GameUserId id = new GameUserId();
		id.setGameId(game.getId());
		id.setUserId(user.getUserId());
		
		if(game.getUsers() == null) {
			game.setUsers(new HashSet<GameUser>());
		}
		
		gameRoom.getGame().getUsers().add(new GameUser(id));
		
		if(gameRoom.getFirstUser() == null) {
			gameRoom.setFirstUser(user.getUserId());
		}else if(gameRoom.getSecondUser() == null) {
			gameRoom.setSecondUser(user.getUserId());
			// P1 fix: the first player starts once the room is full.
			gameRoom.setCurrentTurnUserId(gameRoom.getFirstUser());
		}else {
			return;
		}
		
	}

	@Override
	public void leaveGameRoom(DotsAndBoxesPlayerDto roomPlayerDto) {
		
		GameRoom gameRoom = this.gameRoomRepository.findById(roomPlayerDto.getGameRoomId())
			.orElseThrow(() -> new EntityNotFoundException("Game room not found: " + roomPlayerDto.getGameRoomId()));
		
		User user = null;
		
		try {
			user = restTemplate.getForObject("http://user-service/api/v1/users/id/{id}", User.class, roomPlayerDto.getUserId());
		} catch (Exception e) {
			throw new UserServiceException(e.getMessage());
		}
		
		if(gameRoom.getFirstUser() != null && gameRoom.getFirstUser().equalsIgnoreCase(user.getUserId())) {
			gameRoom.setFirstUser(null);
			removePlayerFromGame(gameRoom, user);
			// P1 fix: hand the turn to the remaining player (null if none) when
			// the leaver was the one on turn.
			if (user.getUserId().equalsIgnoreCase(gameRoom.getCurrentTurnUserId())) {
				gameRoom.setCurrentTurnUserId(gameRoom.getSecondUser());
			}
		}else if(gameRoom.getSecondUser() != null && gameRoom.getSecondUser().equalsIgnoreCase(user.getUserId())) {
			gameRoom.setSecondUser(null);
			removePlayerFromGame(gameRoom, user);
			if (user.getUserId().equalsIgnoreCase(gameRoom.getCurrentTurnUserId())) {
				gameRoom.setCurrentTurnUserId(gameRoom.getFirstUser());
			}
		}else {
			return;
		}
		
	}

	@Override
	public void updateGameRoom(String roomId, String username) {
		GameRoom room = this.gameRoomRepository.findById(roomId)
			.orElseThrow(() -> new EntityNotFoundException("Game room not found: " + roomId));
		room.setActive(false);
		Game game = this.gameService.getGame(room.getGame().getId());
		game.setWinnerUsername(username);
		
	}

	/**
	 * P1 fix: the old leave code called game.getUsers().remove(user) - removing a
	 * dto User from a Set<GameUser> is a type mismatch that is ALWAYS a no-op, so
	 * game_user join rows leaked forever. Delete the row explicitly by composite
	 * key instead.
	 */
	private void removePlayerFromGame(GameRoom gameRoom, User user) {

		Game game = gameRoom.getGame();

		if (game != null && game.getId() != null && user != null && user.getUserId() != null) {
			GameUserId id = new GameUserId();
			id.setGameId(game.getId());
			id.setUserId(user.getUserId());
			gameUserRepository.findById(id).ifPresent(gameUserRepository::delete);
		}
	}

	@Override
	public GameDetailsDto getGameDetails(GameRoom room) {
		
		Game game = room.getGame();
		List<GameBox> gameBoxes = this.gameBoxRepository.findAllByGameId(game.getId());
//		int firstUserScore = room.getFirstUserScore();
//		int secondUserScore = room.getSecondUserScore();
		
		List<Edge> edgesByGame = this.edgeRepository.findAllByGameId(game.getId());
		
		List<BoxDetailsDto> boxDetailsDtos = gameBoxes.stream()
				.map(gameBox -> mapToBoxDetails(gameBox, room.getFirstUser(), room.getSecondUser()))
				.sorted(Comparator.comparingInt(BoxDetailsDto::getOrderBox))
				.toList();
		
		List<EdgeDetailsDto> mappedEdges = mapEdges(edgesByGame, boxDetailsDtos, room.getFirstUser(), room.getSecondUser());
		
		GameDetailsDto gameDetailsDto = new GameDetailsDto();
		gameDetailsDto.setGameId(game.getId());
		gameDetailsDto.setWinnerUsername(game.getWinnerUsername());
		gameDetailsDto.setBoxDetails(boxDetailsDtos);
		gameDetailsDto.setEdges(mappedEdges);
		gameDetailsDto.setGameSize(7);

		return gameDetailsDto;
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
