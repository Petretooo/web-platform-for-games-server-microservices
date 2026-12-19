package dotsandboxes.service.gameroom;

import dotsandboxes.dto.BoxDetailsDto;
import dotsandboxes.dto.DotsAndBoxesPlayerDto;
import dotsandboxes.dto.EdgeDetailsDto;
import dotsandboxes.dto.GameDetailsDto;
import dotsandboxes.dto.User;
import dotsandboxes.model.Box;
import dotsandboxes.model.Edge;
import dotsandboxes.model.Game;
import dotsandboxes.model.GameRoom;
import dotsandboxes.model.Player;
import dotsandboxes.repository.box.BoxRepository;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import dotsandboxes.service.game.GameService;
import dotsandboxes.utils.GameTitle;
import dotsandboxes.utils.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

/**
 * The operations on the dots-and-boxes rooms. Joining a room fills its slots and starts the turn
 * of the first player; leaving removes the player's {@code HAS_MEMBER} relationship from the game
 * explicitly and hands the turn over.
 */
@Service
@Transactional
public class GameRoomServiceImpl implements GameRoomService {

  /**
   * The user-service endpoint resolving a user by id. Wire contract: the api-gateway routes this
   * path; it must not change.
   */
  static final String USER_URL = "http://user-service/api/v1/users/id/{id}";

  /**
   * The message of the error raised for an unknown room id.
   */
  private static final String GAME_ROOM_NOT_FOUND_MESSAGE = "Game room not found: ";

  /**
   * The render symbol of the first player.
   */
  private static final String FIRST_USER_SYMBOL = "X";

  /**
   * The render symbol of the second player.
   */
  private static final String SECOND_USER_SYMBOL = "O";

  /**
   * The size of the board rendered by the clients.
   */
  private static final int GAME_SIZE = 7;

  /**
   * The render color of an undrawn edge.
   */
  private static final String EDGE_WHITE_SMOKE_COLOR_DEFAULT = "whitesmoke";

  /**
   * The render color of an edge drawn by the first player.
   */
  private static final String EDGE_RED_COLOR_FIRST_PLAYER = "red";

  /**
   * The render color of an edge drawn by the second player.
   */
  private static final String EDGE_BLUE_COLOR_SECOND_PLAYER = "blue";

  /**
   * The render color of an unowned box.
   */
  private static final String BOX_TRANSPERENT_GREY_DEFAULT_COLOR = "#ffffff46";

  /**
   * The render color of a box owned by the first player.
   */
  private static final String BOX_TRANSPERENT_RED_COLOR_FIRST_PLAYER = "#e74a4a6c";

  /**
   * The render color of a box owned by the second player.
   */
  private static final String BOX_TRANSPERENT_BLUE_COLOR_SECOND_PLAYER = "#4a4de76c";

  /**
   * The render order of the top edge of a box.
   */
  private static final int TOP_EDGE_ORDER = 1;

  /**
   * The render order of the bottom edge of a box.
   */
  private static final int BOTTOM_EDGE_ORDER = 2;

  /**
   * The render order of the left edge of a box.
   */
  private static final int LEFT_EDGE_ORDER = 3;

  /**
   * The render order of the right edge of a box.
   */
  private static final int RIGHT_EDGE_ORDER = 4;

  /**
   * The number of boxes per board row and column.
   */
  private static final int BOARD_SIZE = 6;

  /**
   * The repository persisting the game rooms.
   */
  private final DotsAndBoxesGameRoomRepository gameRoomRepository;

  /**
   * The repository persisting the boxes of the boards.
   */
  private final BoxRepository boxRepository;

  /**
   * The repository persisting the edges of the boards.
   */
  private final EdgeRepository edgeRepository;

  /**
   * The repository persisting the games; it exists so the membership change of a leaving player
   * can be stored explicitly (P1 fix).
   */
  private final DotsAndBoxesGameRepository gameRepository;

  /**
   * The service creating the games the rooms are played on.
   */
  private final GameService gameService;

  /**
   * The template calling the user service.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the room service over the repositories, the game service and the user-service
   * template.
   *
   * @param gameRoomRepository the repository persisting the game rooms
   * @param boxRepository the repository persisting the boxes of the boards
   * @param edgeRepository the repository persisting the edges of the boards
   * @param gameRepository the repository persisting the games
   * @param gameService the service creating the games the rooms are played on
   * @param restTemplate the template calling the user service
   */
  public GameRoomServiceImpl(
      DotsAndBoxesGameRoomRepository gameRoomRepository,
      BoxRepository boxRepository,
      EdgeRepository edgeRepository,
      DotsAndBoxesGameRepository gameRepository,
      GameService gameService,
      RestTemplate restTemplate) {

    this.gameRoomRepository = gameRoomRepository;
    this.boxRepository = boxRepository;
    this.edgeRepository = edgeRepository;
    this.gameRepository = gameRepository;
    this.gameService = gameService;
    this.restTemplate = restTemplate;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<GameRoom> getAllRooms() {

    return this.gameRoomRepository.findByActiveTrue();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public GameRoom getGameRoom(String gameRoomId) {

    return this.gameRoomRepository.findByGameRoomId(gameRoomId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public GameRoom createTicTacToeGameRoom(String gameRoomName) {

    GameRoom gameRoom = new GameRoom();

    // Neo4j stores assigned ids: the room id is generated here (the MySQL
    // schema auto-numbered it) — a null id would leave the node unaddressable.
    gameRoom.setGameRoomId(UUID.randomUUID().toString());
    gameRoom.setGameRoomName(gameRoomName);
    gameRoom.setGameTitle(GameTitle.DOTSANDBOXES.name());
    gameRoom.setActive(true);
    gameRoom.setFirstUserSymbol(FIRST_USER_SYMBOL);
    gameRoom.setSecondUserSymbol(SECOND_USER_SYMBOL);

    Game game = this.gameService.createGame();
    gameRoom.setGame(game);

    this.gameRoomRepository.save(gameRoom);
    return gameRoom;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void deleteGameRoom(String gameRoomId) {

    GameRoom gameRoom =
        this.gameRoomRepository
            .findById(gameRoomId)
            .orElseThrow(
                () -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + gameRoomId));

    // The old JPA mapping cascaded REMOVE from the room to its game, so deleting
    // a room removed the whole game graph; SDN's deleteById would only remove the
    // room node and orphan the board, so the graph query deletes it explicitly.
    Game game = gameRoom.getGame();
    if (game != null) {
      this.gameRepository.deleteGameGraph(game.getId());
    } else {
      this.gameRoomRepository.deleteById(gameRoomId);
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void joinGameRoom(DotsAndBoxesPlayerDto roomPlayerDto) {

    GameRoom gameRoom = getGameRoom(roomPlayerDto.getGameRoomId());

    User user = fetchUser(roomPlayerDto.getUserId());

    boolean alreadyMember =
        isPlayer(gameRoom.getFirstUser(), user.getUserId())
            || isPlayer(gameRoom.getSecondUser(), user.getUserId());
    if (alreadyMember) {
      return;
    }

    Game game = gameRoom.getGame();

    Player player = new Player(user.getUserId());

    if (game.getPlayers() == null) {
      game.setPlayers(new HashSet<>());
    }

    game.getPlayers().add(player);

    this.gameRepository.save(game);

    if (gameRoom.getFirstUser() == null) {
      gameRoom.setFirstUser(user.getUserId());
    } else if (gameRoom.getSecondUser() == null) {
      gameRoom.setSecondUser(user.getUserId());

      // P1 fix: the first player starts once the room is full.
      gameRoom.setCurrentTurnUserId(gameRoom.getFirstUser());
    }

    // Neo4j has no dirty checking: the slot assignment is persisted explicitly.
    this.gameRoomRepository.save(gameRoom);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void leaveGameRoom(DotsAndBoxesPlayerDto roomPlayerDto) {

    GameRoom gameRoom =
        this.gameRoomRepository
            .findById(roomPlayerDto.getGameRoomId())
            .orElseThrow(
                () ->
                    new EntityNotFoundException(
                        GAME_ROOM_NOT_FOUND_MESSAGE + roomPlayerDto.getGameRoomId()));

    User user = fetchUser(roomPlayerDto.getUserId());

    boolean membershipChanged = false;

    if (isPlayer(gameRoom.getFirstUser(), user.getUserId())) {
      gameRoom.setFirstUser(null);
      removePlayerFromGame(gameRoom, user);

      // P1 fix: hand the turn to the remaining player (null if none) when the
      // leaver was the one on turn.
      if (user.getUserId().equalsIgnoreCase(gameRoom.getCurrentTurnUserId())) {
        gameRoom.setCurrentTurnUserId(gameRoom.getSecondUser());
      }

      membershipChanged = true;
    } else if (isPlayer(gameRoom.getSecondUser(), user.getUserId())) {
      gameRoom.setSecondUser(null);
      removePlayerFromGame(gameRoom, user);

      if (user.getUserId().equalsIgnoreCase(gameRoom.getCurrentTurnUserId())) {
        gameRoom.setCurrentTurnUserId(gameRoom.getFirstUser());
      }

      membershipChanged = true;
    }

    // Neo4j has no dirty checking: the freed slot and the handed-over turn are
    // persisted explicitly, and only when the player actually held a slot.
    if (membershipChanged) {
      this.gameRoomRepository.save(gameRoom);
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void updateGameRoom(String roomId, String username) {

    GameRoom room =
        this.gameRoomRepository
            .findById(roomId)
            .orElseThrow(() -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + roomId));
    room.setActive(false);

    // The winner is recorded on the game the room drags with it, so the single
    // cascading room save persists both changes consistently.
    Game game = room.getGame();
    game.setWinnerUsername(username);

    this.gameRoomRepository.save(room);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public GameDetailsDto getGameDetails(GameRoom room) {

    Game game = room.getGame();

    List<Box> boxes = this.boxRepository.findByGameId(game.getId());

    List<Edge> edgesByGame = this.edgeRepository.findAllByGameId(game.getId());

    List<BoxDetailsDto> boxDetailsDtos =
        boxes.stream()
            .map(box -> mapToBoxDetails(box, room.getFirstUser(), room.getSecondUser()))
            .sorted(Comparator.comparingInt(BoxDetailsDto::getOrderBox))
            .toList();

    List<EdgeDetailsDto> mappedEdges =
        mapEdges(edgesByGame, boxDetailsDtos, room.getFirstUser(), room.getSecondUser());

    GameDetailsDto gameDetailsDto = new GameDetailsDto();
    gameDetailsDto.setGameId(game.getId());
    gameDetailsDto.setWinnerUsername(game.getWinnerUsername());
    gameDetailsDto.setBoxDetails(boxDetailsDtos);
    gameDetailsDto.setEdges(mappedEdges);
    gameDetailsDto.setGameSize(GAME_SIZE);

    return gameDetailsDto;
  }

  /**
   * Removes the {@code HAS_MEMBER} relationship of the leaving player explicitly. The old leave
   * code called {@code game.getUsers().remove(user)} — removing a dto User from a
   * {@code Set<GameUser>} is a type mismatch that is always a no-op — so the membership leaked
   * forever (P1 fix).
   *
   * @param gameRoom the room the player leaves
   * @param user the player leaving
   */
  private void removePlayerFromGame(GameRoom gameRoom, User user) {

    Game game = gameRoom.getGame();

    boolean canDeleteRow =
        game != null && game.getId() != null && user != null && user.getUserId() != null;
    if (!canDeleteRow) {
      return;
    }

    if (game.getPlayers() != null) {
      game.getPlayers().removeIf(player -> player.getUserId().equalsIgnoreCase(user.getUserId()));
    }

    this.gameRepository.save(game);

    // SDN's saves only upsert the current members of a relationship collection — the
    // membership of the removed player is deleted explicitly, together with the player
    // node once no other game references it.
    this.gameRepository.deleteMembership(game.getId(), user.getUserId());
  }

  /**
   * Reads one user from the user service; any failure is reported as a user-service error.
   *
   * @param userId the id of the user to read
   * @return the user with the given id
   */
  private User fetchUser(String userId) {

    try {
      return restTemplate.getForObject(USER_URL, User.class, userId);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
  }

  /**
   * Tells whether the given player id belongs to the given room slot.
   *
   * @param playerId the id recorded in the room slot, null when the slot is free
   * @param userId the id of the player to check
   * @return true when the slot is taken by this player
   */
  private boolean isPlayer(String playerId, String userId) {

    return playerId != null && playerId.equalsIgnoreCase(userId);
  }

  /**
   * Walks the 6×6 board in render order and maps every edge to its client DTO: the top and left
   * edges of each box first, the right edges on the last column, and the bottom edges after the
   * whole board — the render order the clients expect.
   *
   * @param edgesByGame every edge of the game
   * @param boxDetailsDtos the box details of the game, in box order
   * @param firstPlayerId the id of the first player
   * @param secondPlayerId the id of the second player
   * @return the edges of the board, sorted by their render order
   */
  private List<EdgeDetailsDto> mapEdges(
      List<Edge> edgesByGame,
      List<BoxDetailsDto> boxDetailsDtos,
      String firstPlayerId,
      String secondPlayerId) {

    List<EdgeDetailsDto> edges = new ArrayList<>();

    int orderEdge = 0;

    int orderBox = 1;

    List<Edge> lastLines = new ArrayList<>();

    for (int i = 1; i <= BOARD_SIZE; i++) {
      for (int j = 1; j <= BOARD_SIZE; j++) {

        final int order = orderBox;

        BoxDetailsDto box =
            boxDetailsDtos.stream()
                .filter(edge -> edge.getOrderBox() == order)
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

        List<Edge> boxEdges =
            edgesByGame.stream()
                .filter(edge -> edge.getBox().getBoxName().equals(box.getBoxName()))
                .toList();

        Edge topEdge =
            boxEdges.stream()
                .filter(edge -> edge.getOrderEdge() == TOP_EDGE_ORDER)
                .findFirst()
                .orElse(null);
        Edge leftEdge =
            boxEdges.stream()
                .filter(edge -> edge.getOrderEdge() == LEFT_EDGE_ORDER)
                .findFirst()
                .orElse(null);

        edges.add(mapToEdgeDetailsDto(topEdge, orderEdge, firstPlayerId, secondPlayerId));
        orderEdge++;
        edges.add(mapToEdgeDetailsDto(leftEdge, orderEdge, firstPlayerId, secondPlayerId));
        orderEdge++;

        if (j == BOARD_SIZE) {
          Edge rightEdge =
              boxEdges.stream()
                  .filter(edge -> edge.getOrderEdge() == RIGHT_EDGE_ORDER)
                  .findFirst()
                  .orElse(null);
          edges.add(mapToEdgeDetailsDto(rightEdge, orderEdge, firstPlayerId, secondPlayerId));
          orderEdge++;
        }

        if (i == BOARD_SIZE) {
          Edge bottomEdge =
              boxEdges.stream()
                  .filter(edge -> edge.getOrderEdge() == BOTTOM_EDGE_ORDER)
                  .findFirst()
                  .orElse(null);
          lastLines.add(bottomEdge);
        }

        orderBox++;
      }

      if (i == BOARD_SIZE) {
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

  /**
   * Maps one edge to its client DTO, colored after its owner.
   *
   * @param edge the edge to map
   * @param orderEdge the render order of the edge
   * @param firstPlayerId the id of the first player
   * @param secondPlayerId the id of the second player
   * @return the edge details of the edge
   */
  private EdgeDetailsDto mapToEdgeDetailsDto(
      Edge edge, int orderEdge, String firstPlayerId, String secondPlayerId) {

    EdgeDetailsDto edgeDetailsDto = new EdgeDetailsDto();
    edgeDetailsDto.setEdgeAvailable(edge.isEdgeAvailable());
    edgeDetailsDto.setFromDot(edge.getFromDot().getXAxis() + edge.getFromDot().getYAxis());
    edgeDetailsDto.setToDot(edge.getToDot().getXAxis() + edge.getToDot().getYAxis());
    edgeDetailsDto.setUserId(edge.getUserId());
    edgeDetailsDto.setOrderEdge(orderEdge);

    String edgeColor = resolveEdgeColor(edgeDetailsDto.getUserId(), firstPlayerId, secondPlayerId);
    edgeDetailsDto.setEdgeColor(edgeColor);

    return edgeDetailsDto;
  }

  /**
   * Maps one box to its client DTO, colored after its owner.
   *
   * @param box the box to map
   * @param firstPlayerId the id of the first player
   * @param secondPlayerId the id of the second player
   * @return the box details of the box
   */
  private BoxDetailsDto mapToBoxDetails(Box box, String firstPlayerId, String secondPlayerId) {

    BoxDetailsDto boxDetailsDto = new BoxDetailsDto();
    boxDetailsDto.setBoxName(box.getBoxName());
    boxDetailsDto.setBoxAvailable(box.isBoxAvailable());
    boxDetailsDto.setOrderBox(box.getOrderBox());
    boxDetailsDto.setUserId(box.getUserId());

    String boxColor = resolveBoxColor(box.getUserId(), firstPlayerId, secondPlayerId);
    boxDetailsDto.setBoxColor(boxColor);

    return boxDetailsDto;
  }

  /**
   * Picks the render color of an edge after its owner.
   *
   * @param userId the id of the player who drew the edge, null while undrawn
   * @param firstPlayerId the id of the first player
   * @param secondPlayerId the id of the second player
   * @return the render color of the edge
   */
  private String resolveEdgeColor(String userId, String firstPlayerId, String secondPlayerId) {

    if (userId != null && userId.equalsIgnoreCase(firstPlayerId)) {
      return EDGE_RED_COLOR_FIRST_PLAYER;
    }
    if (userId != null && userId.equalsIgnoreCase(secondPlayerId)) {
      return EDGE_BLUE_COLOR_SECOND_PLAYER;
    }
    return EDGE_WHITE_SMOKE_COLOR_DEFAULT;
  }

  /**
   * Picks the render color of a box after its owner.
   *
   * @param userId the id of the player owning the box, null while unowned
   * @param firstPlayerId the id of the first player
   * @param secondPlayerId the id of the second player
   * @return the render color of the box
   */
  private String resolveBoxColor(String userId, String firstPlayerId, String secondPlayerId) {

    if (userId != null && userId.equalsIgnoreCase(firstPlayerId)) {
      return BOX_TRANSPERENT_RED_COLOR_FIRST_PLAYER;
    }
    if (userId != null && userId.equalsIgnoreCase(secondPlayerId)) {
      return BOX_TRANSPERENT_BLUE_COLOR_SECOND_PLAYER;
    }
    return BOX_TRANSPERENT_GREY_DEFAULT_COLOR;
  }
}
