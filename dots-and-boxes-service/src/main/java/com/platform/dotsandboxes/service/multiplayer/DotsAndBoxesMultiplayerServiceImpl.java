package com.platform.dotsandboxes.service.multiplayer;

import com.platform.dotsandboxes.client.UserServiceClient;
import com.platform.dotsandboxes.dto.BoxDetailsDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.dto.EdgeDetailsDto;
import com.platform.dotsandboxes.dto.GameDetailsDto;
import com.platform.dotsandboxes.dto.User;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import com.platform.dotsandboxes.util.UserServiceException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The multiplayer game check, enforced against the server-side truth: the room is re-read from
 * the database, the move is validated and applied, and the boxes, the scores and the turn are
 * derived from the stored board. The client-relayed room object is only used to identify which
 * room to load.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class DotsAndBoxesMultiplayerServiceImpl implements DotsAndBoxesMultiplayerService {

  /**
   * The user-service endpoint resolving the winner by id. Wire contract: the api-gateway routes
   * this path; it must not change.
   */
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
   * The repository persisting the boxes of the boards.
   */
  private final BoxRepository boxRepository;

  /**
   * The repository persisting the edges of the boards.
   */
  private final EdgeRepository edgeRepository;

  /**
   * The declarative client calling the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * {@inheritDoc}
   */
  @Override
  public DotsAndBoxesResultDto checkGame(GameRoom room, DotsAndBoxesDto message) {

    DotsAndBoxesResultDto resultDto = new DotsAndBoxesResultDto();
    resultDto.setSenderId(message == null ? null : message.getSenderId());

    // GAME-09: null room/message is a controlled rejection, not an NPE.
    boolean roomOrMessageMissing = room == null || message == null;
    if (roomOrMessageMissing) {
      resultDto.setTryAgain(true);
      return resultDto;
    }

    String gameRoomId = room.getGameRoomId();
    GameRoom gameRoom = gameRoomRepository.findByGameRoomId(gameRoomId);

    String senderId = message.getSenderId();

    // P0 fix: reject moves before touching any state when the room no longer
    // exists, the sender is not a member, the room is not full yet, or the
    // edge position is malformed. The old code threw StringIndexOutOfBounds
    // (500) on short messages and let any caller overwrite the opponent's
    // already-drawn edges.
    boolean roomIsPlayable =
        gameRoom != null
            && gameRoom.isActive()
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

  private boolean isRoomPlayer(String playerId, String senderId) {

    return playerId != null && playerId.equalsIgnoreCase(senderId);
  }

  private boolean isValidEdgePosition(String edgePosition) {
    // GAME-09: exact "L1-L2" format, in-bounds dots (A-G, 1-7) joined by one
    // step - diagonals, out-of-bounds and trailing characters are rejected
    // here instead of slipping through to the graph.
    if (edgePosition == null || edgePosition.length() != MIN_EDGE_POSITION_LENGTH) {
      return false;
    }
    if (edgePosition.charAt(SEPARATOR_INDEX) != DOT_SEPARATOR) {
      return false;
    }
    char fromLetter = edgePosition.charAt(FROM_DOT_LETTER_INDEX);
    char fromDigit = edgePosition.charAt(FROM_DOT_NUMBER_INDEX);
    char toLetter = edgePosition.charAt(TO_DOT_LETTER_INDEX);
    char toDigit = edgePosition.charAt(TO_DOT_NUMBER_INDEX);
    boolean inBounds =
        isDotLetter(fromLetter)
            && isDotDigit(fromDigit)
            && isDotLetter(toLetter)
            && isDotDigit(toDigit);
    if (!inBounds) {
      return false;
    }
    boolean sameRow = fromLetter == toLetter;
    boolean sameColumn = fromDigit == toDigit;
    boolean adjacent =
        (sameRow && Math.abs(fromDigit - toDigit) == 1)
            || (sameColumn && Math.abs(fromLetter - toLetter) == 1);
    return adjacent;
  }

  private boolean isDotLetter(char letter) {
    return letter >= 'A' && letter < 'A' + GAME_SIZE;
  }

  private boolean isDotDigit(char digit) {
    return digit >= '1' && digit < '1' + GAME_SIZE;
  }

  private GameDetailsDto getGameDetails(
      GameRoom room, DotsAndBoxesDto message, DotsAndBoxesResultDto resultDto) {

    GameDetailsDto gameDetailsDto = new GameDetailsDto();

    String senderId = message.getSenderId();
    String edgePosition = message.getMessage();

    Game game = room.getGame();
    String firstPlayerId = room.getFirstUser();
    String secondPlayerId = room.getSecondUser();
    List<Edge> edgesByGame = this.edgeRepository.findAllByGameId(game.getId());
    List<Edge> drawnEdges = drawEdges(edgesByGame, senderId, edgePosition);
    boolean edgeApplied = !drawnEdges.isEmpty();

    List<Box> boxes = this.boxRepository.findByGameId(game.getId());
    // GAME-10: boxes are claimed only after an accepted edge - a rejected
    // move must never claim (or score) anything.
    List<Box> claimedBoxes =
        edgeApplied ? claimCompletedBoxes(boxes, edgesByGame, senderId) : List.of();
    boolean playAgain = edgeApplied && moveCompletedABox(claimedBoxes, edgesByGame, edgePosition);

    boolean allBoxesUsed = boxes.stream().allMatch(box -> !box.isBoxAvailable());

    if (allBoxesUsed) {
      scoreAndDecideWinner(boxes, room, game, gameDetailsDto, resultDto);
    }

    List<BoxDetailsDto> boxDetailsDtos =
        boxes.stream()
            .map(box -> mapToBoxDetails(box, firstPlayerId, secondPlayerId))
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

    persistMove(room, drawnEdges, claimedBoxes);

    return gameDetailsDto;
  }

  private void persistMove(GameRoom room, List<Edge> drawnEdges, List<Box> claimedBoxes) {

    this.gameRoomRepository.save(room);
    this.edgeRepository.saveAll(drawnEdges);
    this.boxRepository.saveAll(claimedBoxes);
  }

  private void scoreAndDecideWinner(
      List<Box> boxes,
      GameRoom room,
      Game game,
      GameDetailsDto gameDetailsDto,
      DotsAndBoxesResultDto resultDto) {

    long firstUserScore = countBoxesOwnedBy(boxes, room.getFirstUser());
    long secondUserScore = countBoxesOwnedBy(boxes, room.getSecondUser());

    room.setFirstUserScore((int) firstUserScore);
    room.setSecondUserScore((int) secondUserScore);

    String winnerId = null;
    String loserId = null;

    switch (Long.compare(firstUserScore, secondUserScore)) {
      case 1 -> {
        winnerId = room.getFirstUser();
        loserId = room.getSecondUser();
      }
      case -1 -> {
        winnerId = room.getSecondUser();
        loserId = room.getFirstUser();
      }
      default -> resultDto.setDraw(true);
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

  private long countBoxesOwnedBy(List<Box> boxes, String playerId) {

    // GAME-10: unclaimed boxes have a null owner - count null-safely.
    return boxes.stream()
        .filter(box -> box.getUserId() != null && box.getUserId().equalsIgnoreCase(playerId))
        .count();
  }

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

  private List<Box> claimCompletedBoxes(List<Box> boxes, List<Edge> edgesByGame, String senderId) {

    List<Box> claimedBoxes = new ArrayList<>();

    for (Box box : boxes) {

      if (!box.isBoxAvailable()) {
        continue;
      }

      List<Edge> boxEdges = edgesOfBox(edgesByGame, box);

      // GAME-10: a box with no boundary edges in the graph is malformed -
      // allMatch on an empty list would otherwise claim it for free.
      boolean hasBoundaryEdges = !boxEdges.isEmpty();
      boolean allBoxEdgesUsed = boxEdges.stream().allMatch(edge -> !edge.isEdgeAvailable());

      if (!hasBoundaryEdges || !allBoxEdgesUsed) {
        continue;
      }

      box.setBoxAvailable(false);
      box.setUserId(senderId);
      claimedBoxes.add(box);
    }

    return claimedBoxes;
  }

  private boolean moveCompletedABox(
      List<Box> claimedBoxes, List<Edge> edgesByGame, String edgePosition) {

    return claimedBoxes.stream()
        .anyMatch(box -> completesBoxWithMove(edgesOfBox(edgesByGame, box), edgePosition));
  }

  private List<Edge> edgesOfBox(List<Edge> edgesByGame, Box box) {

    return edgesByGame.stream()
        .filter(edge -> edge.getBox() != null && edge.getBox().getBoxId().equals(box.getBoxId()))
        .toList();
  }

  private boolean completesBoxWithMove(List<Edge> edges, String edgePosition) {

    for (Edge edge : edges) {
      boolean isMovedEdge = isCorrectEdge(edgePosition, edge.getFromDot(), edge.getToDot());
      if (isMovedEdge) {
        return true;
      }
    }
    return false;
  }

  private List<Edge> drawEdges(List<Edge> edgesByGame, String senderId, String edgePosition) {

    List<Edge> matchingEdges =
        edgesByGame.stream()
            .filter(edge -> isCorrectEdge(edgePosition, edge.getFromDot(), edge.getToDot()))
            .toList();

    boolean moveTargetsKnownEdge = !matchingEdges.isEmpty();
    if (!moveTargetsKnownEdge) {

      // Position matches no edge of this game.
      return List.of();
    }

    boolean anyCopyAlreadyDrawn = matchingEdges.stream().anyMatch(edge -> !edge.isEdgeAvailable());
    if (anyCopyAlreadyDrawn) {

      // The edge is already drawn - the move is rejected, nothing applied.
      return List.of();
    }

    for (Edge edge : matchingEdges) {
      edge.setEdgeAvailable(false);
      edge.setUserId(senderId);
    }

    return matchingEdges;
  }

  private boolean isCorrectEdge(String edgePosition, Dot fromDot, Dot toDot) {

    if (fromDot == null || toDot == null) {
      return false;
    }
    String fromDotXAxis = String.valueOf(edgePosition.charAt(FROM_DOT_LETTER_INDEX));
    String fromDotYAxis = String.valueOf(edgePosition.charAt(FROM_DOT_NUMBER_INDEX));

    String toDotXAxis = String.valueOf(edgePosition.charAt(TO_DOT_LETTER_INDEX));
    String toDotYAxis = String.valueOf(edgePosition.charAt(TO_DOT_NUMBER_INDEX));
    boolean forward =
        fromDot.getXAxis().equalsIgnoreCase(fromDotXAxis)
            && fromDot.getYAxis().equalsIgnoreCase(fromDotYAxis)
            && toDot.getXAxis().equalsIgnoreCase(toDotXAxis)
            && toDot.getYAxis().equalsIgnoreCase(toDotYAxis);
    // GAME-09: canonicalize endpoint orientation - "A2-A1" is the same edge
    // as the stored "A1-A2".
    boolean reverse =
        fromDot.getXAxis().equalsIgnoreCase(toDotXAxis)
            && fromDot.getYAxis().equalsIgnoreCase(toDotYAxis)
            && toDot.getXAxis().equalsIgnoreCase(fromDotXAxis)
            && toDot.getYAxis().equalsIgnoreCase(fromDotYAxis);

    return forward || reverse;
  }

  private User fetchUser(String userId) {

    try {
      return userServiceClient.findById(userId);
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }
  }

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

  private String resolveEdgeColor(String userId, String firstPlayerId, String secondPlayerId) {

    if (userId != null && userId.equalsIgnoreCase(firstPlayerId)) {
      return EDGE_RED_COLOR_FIRST_PLAYER;
    }
    if (userId != null && userId.equalsIgnoreCase(secondPlayerId)) {
      return EDGE_BLUE_COLOR_SECOND_PLAYER;
    }
    return EDGE_WHITE_SMOKE_COLOR_DEFAULT;
  }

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
