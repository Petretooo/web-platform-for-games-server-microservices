package com.platform.dotsandboxes.service.multiplayer;

import com.platform.dotsandboxes.client.UserServiceClient;
import com.platform.dotsandboxes.dto.BoxDetailsDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.dto.EdgeDetailsDto;
import com.platform.dotsandboxes.dto.GameDetailsDto;
import com.platform.dotsandboxes.dto.User;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import com.platform.dotsandboxes.rules.DotsAndBoxesRules;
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
  public DotsAndBoxesResultDto validateTry(GameRoom room, DotsAndBoxesDto message) {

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
            && DotsAndBoxesRules.isValidEdgePosition(message.getMessage());
    if (!roomIsPlayable) {

      // Move rejected - nothing applied.
      resultDto.setTryAgain(true);
      return resultDto;
    }

    // P1 fix: turn enforcement. The first player starts once the room is
    // full (assigned in joinRoom); completing a box keeps the turn, a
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
    boolean playAgain =
        edgeApplied && DotsAndBoxesRules.moveCompletedABox(claimedBoxes, edgesByGame, edgePosition);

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
    gameDetailsDto.setGameSize(DotsAndBoxesRules.GAME_SIZE);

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

    long firstUserScore = DotsAndBoxesRules.countBoxesOwnedBy(boxes, room.getFirstUser());
    long secondUserScore = DotsAndBoxesRules.countBoxesOwnedBy(boxes, room.getSecondUser());

    room.setFirstUserScore((int) firstUserScore);
    room.setSecondUserScore((int) secondUserScore);

    String winnerId = null;
    String loserId = null;

    switch (DotsAndBoxesRules.decideWinner(firstUserScore, secondUserScore)) {
      case FIRST_PLAYER_WINS -> {
        winnerId = room.getFirstUser();
        loserId = room.getSecondUser();
      }
      case SECOND_PLAYER_WINS -> {
        winnerId = room.getSecondUser();
        loserId = room.getFirstUser();
      }
      case DRAW -> resultDto.setDraw(true);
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

  private void advanceTurn(GameRoom room, String senderId, boolean edgeApplied, boolean playAgain) {

    String nextTurnUserId =
        DotsAndBoxesRules.nextTurnUserId(
            room.getFirstUser(), room.getSecondUser(), senderId, edgeApplied, playAgain);
    if (nextTurnUserId != null) {
      room.setCurrentTurnUserId(nextTurnUserId);
    }
  }

  private List<Box> claimCompletedBoxes(List<Box> boxes, List<Edge> edgesByGame, String senderId) {

    List<Box> claimedBoxes = new ArrayList<>();

    for (Box box : boxes) {

      if (!box.isBoxAvailable()) {
        continue;
      }

      List<Edge> boxEdges = DotsAndBoxesRules.edgesOfBox(edgesByGame, box);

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

  private List<Edge> drawEdges(List<Edge> edgesByGame, String senderId, String edgePosition) {

    List<Edge> matchingEdges =
        edgesByGame.stream()
            .filter(edge ->
                DotsAndBoxesRules.isCorrectEdge(edgePosition, edge.getFromDot(), edge.getToDot()))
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

    for (int i = 1; i <= DotsAndBoxesRules.BOARD_SIZE; i++) {
      for (int j = 1; j <= DotsAndBoxesRules.BOARD_SIZE; j++) {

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
                .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.TOP_EDGE_ORDER)
                .findFirst()
                .orElse(null);
        Edge leftEdge =
            boxEdges.stream()
                .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.LEFT_EDGE_ORDER)
                .findFirst()
                .orElse(null);

        edges.add(mapToEdgeDetailsDto(topEdge, orderEdge, firstPlayerId, secondPlayerId));
        orderEdge++;
        edges.add(mapToEdgeDetailsDto(leftEdge, orderEdge, firstPlayerId, secondPlayerId));
        orderEdge++;

        if (j == DotsAndBoxesRules.BOARD_SIZE) {
          Edge rightEdge =
              boxEdges.stream()
                  .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.RIGHT_EDGE_ORDER)
                  .findFirst()
                  .orElse(null);
          edges.add(mapToEdgeDetailsDto(rightEdge, orderEdge, firstPlayerId, secondPlayerId));
          orderEdge++;
        }

        if (i == DotsAndBoxesRules.BOARD_SIZE) {
          Edge bottomEdge =
              boxEdges.stream()
                  .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.BOTTOM_EDGE_ORDER)
                  .findFirst()
                  .orElse(null);
          lastLines.add(bottomEdge);
        }

        orderBox++;
      }

      if (i == DotsAndBoxesRules.BOARD_SIZE) {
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

    String edgeColor =
        DotsAndBoxesRules.resolveEdgeColor(
            edgeDetailsDto.getUserId(), firstPlayerId, secondPlayerId);
    edgeDetailsDto.setEdgeColor(edgeColor);

    return edgeDetailsDto;
  }

  private BoxDetailsDto mapToBoxDetails(Box box, String firstPlayerId, String secondPlayerId) {

    BoxDetailsDto boxDetailsDto = new BoxDetailsDto();
    boxDetailsDto.setBoxName(box.getBoxName());
    boxDetailsDto.setBoxAvailable(box.isBoxAvailable());
    boxDetailsDto.setOrderBox(box.getOrderBox());
    boxDetailsDto.setUserId(box.getUserId());
    String boxColor =
        DotsAndBoxesRules.resolveBoxColor(box.getUserId(), firstPlayerId, secondPlayerId);
    boxDetailsDto.setBoxColor(boxColor);

    return boxDetailsDto;
  }
}
