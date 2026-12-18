package dotsandboxes.service.multiplayer;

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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

/**
 * The multiplayer game check, enforced against the server-side truth: the room is re-read from
 * the database, the move is validated and applied, and the boxes, the scores and the turn are
 * derived from the stored board. The client-relayed room object is only used to identify which
 * room to load.
 */
@Service
@Transactional
public class DotsAndBoxesMultiplayerServiceImpl implements DotsAndBoxesMultiplayerService {

  /**
   * The user-service endpoint resolving the winner by id. Wire contract: the api-gateway routes
   * this path; it must not change.
   */
  static final String USER_URL = "http://user-service/api/v1/users/id/{id}";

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
   * The index of the letter of the from-dot inside an edge position.
   */
  private static final int FROM_DOT_LETTER_INDEX = 0;

  /**
   * The index of the number of the from-dot inside an edge position.
   */
  private static final int FROM_DOT_NUMBER_INDEX = 1;

  /**
   * The index of the separator inside an edge position.
   */
  private static final int SEPARATOR_INDEX = 2;

  /**
   * The index of the letter of the to-dot inside an edge position.
   */
  private static final int TO_DOT_LETTER_INDEX = 3;

  /**
   * The index of the number of the to-dot inside an edge position.
   */
  private static final int TO_DOT_NUMBER_INDEX = 4;

  /**
   * The separator between the two dots of an edge position.
   */
  private static final char DOT_SEPARATOR = '-';

  /**
   * The minimal length of an edge position carrying both dots.
   */
  private static final int MIN_EDGE_POSITION_LENGTH = 5;

  /**
   * The repository persisting the game rooms.
   */
  private final DotsAndBoxesGameRoomRepository gameRoomRepository;

  /**
   * The repository persisting the box join rows of the games.
   */
  private final GameBoxRepository gameBoxRepository;

  /**
   * The repository persisting the edges of the boards.
   */
  private final EdgeRepository edgeRepository;

  /**
   * The template calling the user service.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the multiplayer service over the repositories and the user-service template.
   *
   * @param gameRoomRepository the repository persisting the game rooms
   * @param gameBoxRepository the repository persisting the box join rows of the games
   * @param edgeRepository the repository persisting the edges of the boards
   * @param restTemplate the template calling the user service
   */
  public DotsAndBoxesMultiplayerServiceImpl(
      DotsAndBoxesGameRoomRepository gameRoomRepository,
      GameBoxRepository gameBoxRepository,
      EdgeRepository edgeRepository,
      RestTemplate restTemplate) {

    this.gameRoomRepository = gameRoomRepository;
    this.gameBoxRepository = gameBoxRepository;
    this.edgeRepository = edgeRepository;
    this.restTemplate = restTemplate;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public DotsAndBoxesResultDto checkGame(GameRoom room, DotsAndBoxesDto message) {

    String gameRoomId = room.getGameRoomId();
    GameRoom gameRoom = gameRoomRepository.findByGameRoomId(gameRoomId);

    String senderId = message.getSenderId();

    DotsAndBoxesResultDto resultDto = new DotsAndBoxesResultDto();
    resultDto.setSenderId(senderId);

    // P0 fix: reject moves before touching any state when the room no longer
    // exists, the sender is not a member, the room is not full yet, or the
    // edge position is malformed. The old code threw StringIndexOutOfBounds
    // (500) on short messages and let any caller overwrite the opponent's
    // already-drawn edges.
    boolean roomIsPlayable =
        gameRoom != null
            && gameRoom.getFirstUser() != null
            && gameRoom.getSecondUser() != null
            && (isRoomPlayer(gameRoom.getFirstUser(), senderId)
                || isRoomPlayer(gameRoom.getSecondUser(), senderId))
            && isValidEdgePosition(message.getMessage());
    if (!roomIsPlayable) {

      // Move rejected - nothing applied.
      resultDto.setTryAgain(true);
      return resultDto;
    }

    // P1 fix: turn enforcement. The first player starts once the room is
    // full (assigned in joinGameRoom); completing a box keeps the turn, a
    // normal move passes it to the opponent. A NULL turn (legacy room)
    // accepts the first move and assigns it there.
    String currentTurn = gameRoom.getCurrentTurnUserId();
    boolean isSendersTurn = currentTurn == null || currentTurn.equalsIgnoreCase(senderId);
    if (!isSendersTurn) {

      // Not this player's turn - move rejected.
      resultDto.setTryAgain(true);
      return resultDto;
    }

    GameDetailsDto gameDetailsDto = getGameDetails(gameRoom, message, resultDto);
    resultDto.setGameDetails(gameDetailsDto);

    return resultDto;
  }

  /**
   * Tells whether the given player id belongs to the given room slot.
   *
   * @param playerId the id recorded in the room slot
   * @param senderId the id of the player sending the move
   * @return true when the slot is taken by this player
   */
  private boolean isRoomPlayer(String playerId, String senderId) {

    return playerId != null && playerId.equalsIgnoreCase(senderId);
  }

  /**
   * Tells whether the given edge position carries the "A1-B2" shape: the from-dot at chars 0-1,
   * the separator at char 2 and the to-dot at chars 3-4.
   *
   * @param edgePosition the edge position sent by the player
   * @return true when the position can be parsed
   */
  private boolean isValidEdgePosition(String edgePosition) {

    boolean hasMinimalLength =
        edgePosition != null && edgePosition.length() >= MIN_EDGE_POSITION_LENGTH;
    return hasMinimalLength && edgePosition.charAt(SEPARATOR_INDEX) == DOT_SEPARATOR;
  }

  /**
   * Applies one accepted move to the stored board and reports the outcome: the boxes completed by
   * the move, the scores and the winner once the board is full, and the next turn.
   *
   * @param room the server-side room the move is played in
   * @param message the edge move sent by the player
   * @param resultDto the result the outcome is written to
   * @return the full board state after the move
   */
  private GameDetailsDto getGameDetails(
      GameRoom room, DotsAndBoxesDto message, DotsAndBoxesResultDto resultDto) {

    GameDetailsDto gameDetailsDto = new GameDetailsDto();

    String senderId = message.getSenderId();
    String edgePosition = message.getMessage();

    Game game = room.getGame();
    String firstPlayerId = room.getFirstUser();
    String secondPlayerId = room.getSecondUser();

    List<Edge> edgesByGame = this.edgeRepository.findAllByGameId(game.getId());
    boolean edgeApplied = checkEdge(edgesByGame, senderId, edgePosition);

    List<GameBox> gameBoxes = this.gameBoxRepository.findAllByGameId(game.getId());
    boolean playAgain = edgeApplied && checkBox(gameBoxes, senderId, edgePosition);

    boolean allBoxesUsed = gameBoxes.stream().allMatch(box -> !box.isBoxAvailable());

    if (allBoxesUsed) {
      scoreAndDecideWinner(gameBoxes, room, game, gameDetailsDto, resultDto);
    }

    List<BoxDetailsDto> boxDetailsDtos =
        gameBoxes.stream()
            .map(gameBox -> mapToBoxDetails(gameBox, firstPlayerId, secondPlayerId))
            .sorted(Comparator.comparingInt(BoxDetailsDto::getOrderBox))
            .toList();

    List<EdgeDetailsDto> mappedEdges =
        mapEdges(edgesByGame, boxDetailsDtos, firstPlayerId, secondPlayerId);

    gameDetailsDto.setGameId(game.getId());
    gameDetailsDto.setWinnerUsername(game.getWinnerUsername());
    gameDetailsDto.setBoxDetails(boxDetailsDtos);
    gameDetailsDto.setEdges(mappedEdges);
    gameDetailsDto.setGameSize(GAME_SIZE);

    // P0 fix: tryAgain now also signals "move rejected" (edge already drawn or
    // not part of this game) so the client knows to retry.
    resultDto.setTryAgain(playAgain || !edgeApplied);

    advanceTurn(room, senderId, edgeApplied, playAgain);

    return gameDetailsDto;
  }

  /**
   * Counts the boxes of the full board per player, records the winner when one of them leads and
   * closes the room. A finished room must leave the active lobby list (P1 fix: previously
   * completed games stayed active forever).
   *
   * @param gameBoxes the box rows of the game
   * @param room the server-side room the game is played in
   * @param game the game whose winner is recorded
   * @param gameDetailsDto the details the winner username is written to
   * @param resultDto the result the winner, the loser and the draw flag are written to
   */
  private void scoreAndDecideWinner(
      List<GameBox> gameBoxes,
      GameRoom room,
      Game game,
      GameDetailsDto gameDetailsDto,
      DotsAndBoxesResultDto resultDto) {

    long firstUserScore = countBoxesOwnedBy(gameBoxes, room.getFirstUser());
    long secondUserScore = countBoxesOwnedBy(gameBoxes, room.getSecondUser());

    room.setFirstUserScore((int) firstUserScore);
    room.setSecondUserScore((int) secondUserScore);

    String winnerId = null;
    String loserId = null;

    if (firstUserScore > secondUserScore) {
      winnerId = room.getFirstUser();
      loserId = room.getSecondUser();
    } else if (secondUserScore > firstUserScore) {
      winnerId = room.getSecondUser();
      loserId = room.getFirstUser();
    } else {
      resultDto.setDraw(true);
    }

    if (winnerId != null) {
      User winnerUser = fetchUser(winnerId);

      if (winnerUser != null) {
        gameDetailsDto.setWinnerUsername(winnerUser.getUsername());
        game.setWinnerUsername(winnerUser.getUsername());
        resultDto.setWinnerId(winnerId);
        resultDto.setLoserId(loserId);
      }
    }

    // P1 fix (pulled forward, one line): a finished room must leave the
    // active lobby list - previously completed games stayed active forever.
    room.setActive(false);
  }

  /**
   * Counts the boxes owned by one player.
   *
   * @param gameBoxes the box rows of the game
   * @param playerId the id of the player whose boxes are counted
   * @return the number of boxes owned by the player
   */
  private long countBoxesOwnedBy(List<GameBox> gameBoxes, String playerId) {

    return gameBoxes.stream()
        .filter(gameBox -> gameBox.getUserId().equalsIgnoreCase(playerId))
        .count();
  }

  /**
   * Advances the turn after an accepted move: completing a box (playAgain) keeps the turn with
   * the mover, otherwise it passes to the opponent. The room entity is managed, so dirty checking
   * persists it (P1 fix).
   *
   * @param room the server-side room the move was played in
   * @param senderId the id of the player who moved
   * @param edgeApplied whether the move was applied to the board
   * @param playAgain whether the move completed a box
   */
  private void advanceTurn(GameRoom room, String senderId, boolean edgeApplied, boolean playAgain) {

    if (!edgeApplied) {
      return;
    }

    if (playAgain) {
      room.setCurrentTurnUserId(senderId);
      return;
    }

    String competitorId =
        senderId.equalsIgnoreCase(room.getFirstUser()) ? room.getSecondUser() : room.getFirstUser();
    room.setCurrentTurnUserId(competitorId);
  }

  /**
   * Claims every still-available box whose four edges are all drawn, starting with the box the
   * move completed.
   *
   * @param gameBoxes the box rows of the game
   * @param senderId the id of the player who moved
   * @param edgePosition the edge position of the move
   * @return true when the move completed a box (the mover keeps the turn)
   */
  private boolean checkBox(List<GameBox> gameBoxes, String senderId, String edgePosition) {

    boolean playAgain = false;

    for (GameBox gameBox : gameBoxes) {

      if (!gameBox.isBoxAvailable()) {
        continue;
      }

      Box box = gameBox.getBox();

      List<Edge> edges =
          box.getEdges().stream()
              .filter(edge -> edge.getGameId().equalsIgnoreCase(gameBox.getGame().getId()))
              .toList();

      boolean allBoxEdgesUsed = edges.stream().allMatch(edge -> !edge.isEdgeAvailable());

      if (!allBoxEdgesUsed) {
        continue;
      }

      gameBox.setBoxAvailable(false);
      gameBox.setUserId(senderId);

      if (!playAgain && completesBoxWithMove(edges, edgePosition)) {
        playAgain = true;
      }
    }

    return playAgain;
  }

  /**
   * Tells whether the move completed a box: one of the box's drawn edges is the edge of the move.
   *
   * @param edges the four edges of the box, all drawn
   * @param edgePosition the edge position of the move
   * @return true when the move is one of the box's edges
   */
  private boolean completesBoxWithMove(List<Edge> edges, String edgePosition) {

    for (Edge edge : edges) {
      boolean isMovedEdge = isCorrectEdge(edgePosition, edge.getFromDot(), edge.getToDot());
      if (isMovedEdge) {
        return true;
      }
    }
    return false;
  }

  /**
   * Applies one edge move in two passes. Pass one validates that the targeted edge is still
   * available: interior edges are stored twice (once per adjacent box), and if ANY matching copy
   * is already drawn, the whole move is rejected instead of silently overwriting the existing
   * owner (P0 fix). Pass two applies the move to every matching copy so the duplicate rows stay
   * consistent (P0 fix).
   *
   * @param edgesByGame every edge of the game
   * @param senderId the id of the player who moved
   * @param edgePosition the edge position of the move
   * @return true when the move was applied, false when it was rejected
   */
  private boolean checkEdge(List<Edge> edgesByGame, String senderId, String edgePosition) {

    boolean matched = false;
    for (Edge edge : edgesByGame) {

      Dot fromDot = edge.getFromDot();
      Dot toDot = edge.getToDot();

      if (isCorrectEdge(edgePosition, fromDot, toDot)) {
        if (!edge.isEdgeAvailable()) {
          return false;
        }
        matched = true;
      }
    }

    if (!matched) {

      // Position matches no edge of this game.
      return false;
    }

    for (Edge edge : edgesByGame) {

      Dot fromDot = edge.getFromDot();
      Dot toDot = edge.getToDot();

      if (isCorrectEdge(edgePosition, fromDot, toDot)) {
        edge.setEdgeAvailable(false);
        edge.setUserId(senderId);
      }
    }

    return true;
  }

  /**
   * Tells whether the given dots are the from-dot and the to-dot of the edge position.
   *
   * @param edgePosition the edge position in the "A1-B2" format
   * @param fromDot the dot the edge starts at
   * @param toDot the dot the edge ends at
   * @return true when the dots match the position
   */
  private boolean isCorrectEdge(String edgePosition, Dot fromDot, Dot toDot) {

    String fromDotXAxis = String.valueOf(edgePosition.charAt(FROM_DOT_LETTER_INDEX));
    String fromDotYAxis = String.valueOf(edgePosition.charAt(FROM_DOT_NUMBER_INDEX));

    String toDotXAxis = String.valueOf(edgePosition.charAt(TO_DOT_LETTER_INDEX));
    String toDotYAxis = String.valueOf(edgePosition.charAt(TO_DOT_NUMBER_INDEX));

    boolean fromDotMatches =
        fromDot.getXAxis().equalsIgnoreCase(fromDotXAxis)
            && fromDot.getYAxis().equalsIgnoreCase(fromDotYAxis);
    boolean toDotMatches =
        toDot.getXAxis().equalsIgnoreCase(toDotXAxis)
            && toDot.getYAxis().equalsIgnoreCase(toDotYAxis);

    return fromDotMatches && toDotMatches;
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
   * @param gameBox the box row to map
   * @param firstPlayerId the id of the first player
   * @param secondPlayerId the id of the second player
   * @return the box details of the box
   */
  private BoxDetailsDto mapToBoxDetails(
      GameBox gameBox, String firstPlayerId, String secondPlayerId) {

    BoxDetailsDto boxDetailsDto = new BoxDetailsDto();
    boxDetailsDto.setBoxName(gameBox.getBox().getBoxName());
    boxDetailsDto.setBoxAvailable(gameBox.isBoxAvailable());
    boxDetailsDto.setOrderBox(gameBox.getBox().getOrderBox());
    boxDetailsDto.setUserId(gameBox.getUserId());

    String boxColor = resolveBoxColor(gameBox.getUserId(), firstPlayerId, secondPlayerId);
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
