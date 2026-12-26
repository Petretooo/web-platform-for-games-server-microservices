package com.platform.dotsandboxes.service.multiplayer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.room.RoomState;
import com.platform.common.room.RoomStateMachine;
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
import com.platform.dotsandboxes.model.ProcessedMove;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import com.platform.dotsandboxes.repository.processedmove.ProcessedMoveRepository;
import com.platform.dotsandboxes.rules.DotsAndBoxesRules;
import com.platform.dotsandboxes.service.board.DotsAndBoxesBoardMapper;
import com.platform.dotsandboxes.util.UserServiceException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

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
   * The store of accepted moves for idempotency (GAME-14).
   */
  private final ProcessedMoveRepository processedMoveRepository;

  private final ObjectMapper objectMapper = new ObjectMapper();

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

    resultDto.setMoveId(message.getMoveId());
    if (gameRoom != null) {
      resultDto.setGameVersion(gameRoom.getVersion());
    }

    // GAME-14: a retry of an already-accepted move returns the stored result
    // verbatim instead of re-claiming (the edge is now drawn and the version
    // has moved on) or applying the move twice.
    if (message.getMoveId() != null && gameRoom != null) {
      DotsAndBoxesResultDto stored = findStoredResult(gameRoomId, message.getMoveId());
      if (stored != null) {
        return stored;
      }
    }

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

    // GAME-12: the pre-checks above are only a fast path on a stale read.
    // The atomic claim is authoritative: it re-validates activity, membership,
    // turn and the room version in one conditional write and bumps the version,
    // so two parallel claims of the same edge cannot both apply. A lost claim
    // (concurrent move, stale version, room closed) rejects the move and
    // persists nothing - the client retries against the fresh board.
    // GAME-14: when the client sent an expectedVersion, the claim is checked
    // against it instead of the stale read, so a stale move loses the claim
    // and is rejected with the current version as resync metadata.
    long expectedVersion =
        message.getExpectedVersion() != null ? message.getExpectedVersion() : gameRoom.getVersion();
    Optional<GameRoom> claimed =
        gameRoomRepository.claimMove(gameRoomId, expectedVersion, senderId);
    if (claimed.isEmpty()) {
      GameRoom current = gameRoomRepository.findByGameRoomId(gameRoomId);
      if (current != null) {
        resultDto.setGameVersion(current.getVersion());
      }
      resultDto.setTryAgain(true);
      return resultDto;
    }

    // Re-read the room (game expanded, version bumped) so the edge/box state
    // applied below is the committed state after the claim, not the stale read.
    GameRoom claimedRoom = gameRoomRepository.findByGameRoomId(gameRoomId);
    if (claimedRoom == null) {
      resultDto.setTryAgain(true);
      return resultDto;
    }

    GameDetailsDto gameDetailsDto = getGameDetails(claimedRoom, message, resultDto);
    resultDto.setGameDetails(gameDetailsDto);

    // GAME-14: stamp the result with the authoritative version after the move
    // (a finalizing close bumps it again) and persist it for idempotent retries.
    GameRoom afterMove = gameRoomRepository.findByGameRoomId(gameRoomId);
    if (afterMove != null) {
      resultDto.setGameVersion(afterMove.getVersion());
    }
    if (message.getMoveId() != null) {
      storeResult(gameRoomId, message, resultDto);
    }

    return resultDto;
  }

  private DotsAndBoxesResultDto findStoredResult(String gameRoomId, String moveId) {

    return this.processedMoveRepository
        .findByGameRoomIdAndMoveId(gameRoomId, moveId)
        .flatMap(stored -> {
          try {
            return Optional.of(
                this.objectMapper.readValue(stored.getResultJson(), DotsAndBoxesResultDto.class));
          } catch (JsonProcessingException exception) {
            // Unreadable stored result: fall through to normal validation,
            // where the claim and version guards still apply.
            return Optional.empty();
          }
        })
        .orElse(null);
  }

  private void storeResult(
      String gameRoomId, DotsAndBoxesDto message, DotsAndBoxesResultDto resultDto) {

    try {
      ProcessedMove processed = new ProcessedMove();
      processed.setId(gameRoomId + ":" + message.getMoveId());
      processed.setGameRoomId(gameRoomId);
      processed.setMoveId(message.getMoveId());
      processed.setSenderId(message.getSenderId());
      processed.setResultJson(this.objectMapper.writeValueAsString(resultDto));
      processed.setResultingVersion(resultDto.getGameVersion());
      this.processedMoveRepository.save(processed);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException("Could not persist accepted move result", exception);
    }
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

    // GAME-13: the first accepted edge starts the game.
    if (edgeApplied) {
      RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
      if (current == RoomState.WAITING || current == RoomState.READY) {
        room.setRoomState(RoomStateMachine.transition(current, RoomState.RUNNING));
        room.setActive(RoomStateMachine.isActive(room.getRoomState()));
      }
    }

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
        DotsAndBoxesBoardMapper.mapBoxes(boxes, firstPlayerId, secondPlayerId);

    List<EdgeDetailsDto> mappedEdges =
        DotsAndBoxesBoardMapper.mapEdges(
            edgesByGame, boxDetailsDtos, firstPlayerId, secondPlayerId);

    gameDetailsDto.setGameId(game.getId());
    gameDetailsDto.setWinnerUsername(game.getWinnerUsername());
    gameDetailsDto.setBoxDetails(boxDetailsDtos);
    gameDetailsDto.setEdges(mappedEdges);
    gameDetailsDto.setGameSize(DotsAndBoxesRules.GAME_SIZE);
    gameDetailsDto.setGameVersion(room.getVersion());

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

    // GAME-13: a finished room leaves the active lobby list through the
    // guarded state machine instead of only flipping the active flag.
    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    if (!RoomStateMachine.isTerminal(current)) {
      if (current == RoomState.CREATED) {
        room.setRoomState(RoomStateMachine.transition(current, RoomState.WAITING));
        current = RoomState.WAITING;
      }
      room.setRoomState(RoomStateMachine.moveTo(current, RoomState.FINISHED));
    }
    room.setActive(RoomStateMachine.isActive(room.getRoomState()));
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
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
  }
}
