package com.platform.dotsandboxes.service.gameroom;

import com.platform.common.room.RoomState;
import com.platform.common.room.RoomStateMachine;
import com.platform.common.security.AuthenticatedUser;
import com.platform.dotsandboxes.client.UserServiceClient;
import com.platform.dotsandboxes.dto.BoxDetailsDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesPlayerDto;
import com.platform.dotsandboxes.dto.EdgeDetailsDto;
import com.platform.dotsandboxes.dto.GameDetailsDto;
import com.platform.dotsandboxes.dto.User;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.model.Player;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import com.platform.dotsandboxes.rules.DotsAndBoxesRules;
import com.platform.dotsandboxes.service.board.DotsAndBoxesBoardMapper;
import com.platform.dotsandboxes.service.game.GameService;
import com.platform.dotsandboxes.util.GameTitle;
import com.platform.dotsandboxes.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/**
 * The operations on the dots-and-boxes rooms. Joining a room fills its slots and starts the turn
 * of the first player; leaving removes the player's {@code HAS_MEMBER} relationship from the game
 * explicitly and hands the turn over.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class GameRoomServiceImpl implements GameRoomService {

  /**
   * The user-service endpoint resolving a user by id. Wire contract: the api-gateway routes this
   * path; it must not change.
   */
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
   * The declarative client calling the user service.
   */
  private final UserServiceClient userServiceClient;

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
  public GameRoom getRoom(String gameRoomId) {

    GameRoom room = this.gameRoomRepository.findByGameRoomId(gameRoomId);
    if (room == null) {
      throw new jakarta.persistence.EntityNotFoundException("Game room not found: " + gameRoomId);
    }
    return room;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public GameRoom createRoom(String gameRoomName) {

    GameRoom gameRoom = new GameRoom();

    // Neo4j stores assigned ids: the room id is generated here (the MySQL
    // schema auto-numbered it) — a null id would leave the node unaddressable.
    gameRoom.setGameRoomId(UUID.randomUUID().toString());
    gameRoom.setGameRoomName(gameRoomName);
    gameRoom.setGameTitle(GameTitle.DOTSANDBOXES.name());
    gameRoom.setActive(true);
    gameRoom.setRoomState(RoomState.CREATED);
    gameRoom.setVersion(0L);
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
  public void deleteRoom(String gameRoomId) {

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
  public void joinRoom(DotsAndBoxesPlayerDto roomPlayerDto) {

    User user = fetchUser(roomPlayerDto.getUserId());

    if (user == null) {
      return;
    }

    // SEC-01: the body userId must belong to the verified principal.
    AuthenticatedUser.requireUsernameEquals(user.getUsername());

    // RT-04: seating is a version compare-and-swap claim, not a check-then-act
    // write - two simultaneous joins cannot both see a free slot and overfill
    // the room. A lost claim re-reads the room and retries against the new
    // state; a full room, a terminal room, or an already-seated player is a
    // no-op, so a third player never changes the slots.
    boolean claimed = false;
    for (int attempt = 0; attempt < 3 && !claimed; attempt++) {

      GameRoom gameRoom =
          this.gameRoomRepository
              .findById(roomPlayerDto.getGameRoomId())
              .orElseThrow(() ->
                  new EntityNotFoundException(
                      GAME_ROOM_NOT_FOUND_MESSAGE + roomPlayerDto.getGameRoomId()));

      boolean alreadyMember =
          isPlayer(gameRoom.getFirstUser(), user.getUserId())
              || isPlayer(gameRoom.getSecondUser(), user.getUserId());
      if (alreadyMember) {
        return;
      }

      if (RoomStateMachine.isTerminal(RoomStateMachine.stateOrCreated(gameRoom.getRoomState()))) {
        return;
      }

      // GAME-04: capacity first - a full room records no Player association.
      if (gameRoom.getFirstUser() != null && gameRoom.getSecondUser() != null) {
        return;
      }

      if (this.gameRoomRepository
          .joinRoomClaim(roomPlayerDto.getGameRoomId(), gameRoom.getVersion(), user.getUserId())
          .isEmpty()) {
        continue;
      }

      // The claim won: re-read the room so the Player association is recorded
      // against the seated state, not the stale read.
      GameRoom seated =
          this.gameRoomRepository
              .findById(roomPlayerDto.getGameRoomId())
              .orElseThrow(() ->
                  new EntityNotFoundException(
                      GAME_ROOM_NOT_FOUND_MESSAGE + roomPlayerDto.getGameRoomId()));
      Game game = seated.getGame();
      if (game != null) {
        if (game.getPlayers() == null) {
          game.setPlayers(new HashSet<>());
        }
        boolean alreadyAssociated =
            game.getPlayers().stream()
                .anyMatch(player -> player.getUserId().equalsIgnoreCase(user.getUserId()));
        if (!alreadyAssociated) {
          game.getPlayers().add(new Player(user.getUserId()));
          this.gameRepository.save(game);
        }
      }
      claimed = true;
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void leaveRoom(DotsAndBoxesPlayerDto roomPlayerDto) {

    GameRoom gameRoom =
        this.gameRoomRepository
            .findById(roomPlayerDto.getGameRoomId())
            .orElseThrow(() ->
                new EntityNotFoundException(
                    GAME_ROOM_NOT_FOUND_MESSAGE + roomPlayerDto.getGameRoomId()));

    User user = fetchUser(roomPlayerDto.getUserId());

    // SEC-01: the body userId must belong to the verified principal.
    AuthenticatedUser.requireUsernameEquals(user.getUsername());

    boolean membershipChanged = false;

    if (isPlayer(gameRoom.getFirstUser(), user.getUserId())) {
      gameRoom.setFirstUser(null);
      gameRoom.setFirstUserReady(false);
      removePlayerFromGame(gameRoom, user);

      // P1 fix: hand the turn to the remaining player (null if none) when the
      // leaver was the one on turn.
      if (user.getUserId().equalsIgnoreCase(gameRoom.getCurrentTurnUserId())) {
        gameRoom.setCurrentTurnUserId(gameRoom.getSecondUser());
      }

      membershipChanged = true;
    } else if (isPlayer(gameRoom.getSecondUser(), user.getUserId())) {
      gameRoom.setSecondUser(null);
      gameRoom.setSecondUserReady(false);
      removePlayerFromGame(gameRoom, user);

      if (user.getUserId().equalsIgnoreCase(gameRoom.getCurrentTurnUserId())) {
        gameRoom.setCurrentTurnUserId(gameRoom.getFirstUser());
      }

      membershipChanged = true;
    }

    // GAME-13: leaving mid-game abandons the room; leaving the last seated
    // player before the game starts expires it; otherwise a READY room
    // falls back to WAITING.
    if (membershipChanged) {
      RoomState current = RoomStateMachine.stateOrCreated(gameRoom.getRoomState());
      boolean roomEmpty = gameRoom.getFirstUser() == null && gameRoom.getSecondUser() == null;
      if (current == RoomState.RUNNING) {
        gameRoom.setRoomState(RoomStateMachine.transition(current, RoomState.ABANDONED));
      } else if (roomEmpty && (current == RoomState.CREATED || current == RoomState.WAITING)) {
        gameRoom.setRoomState(RoomStateMachine.transition(current, RoomState.EXPIRED));
      } else if (current == RoomState.READY) {
        gameRoom.setRoomState(RoomStateMachine.transition(current, RoomState.WAITING));
      }
      gameRoom.setActive(RoomStateMachine.isActive(gameRoom.getRoomState()));

      // Neo4j has no dirty checking: the freed slot and the handed-over turn are
      // persisted explicitly, and only when the player actually held a slot.
      this.gameRoomRepository.save(gameRoom);
    }
  }

  @Override
  public void markReady(String gameRoomId, String userId) {

    GameRoom room =
        this.gameRoomRepository
            .findById(gameRoomId)
            .orElseThrow(
                () -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + gameRoomId));

    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    if (RoomStateMachine.isTerminal(current)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Room is terminal (" + current + ") and cannot accept readiness");
    }
    if (!isPlayer(room.getFirstUser(), userId) && !isPlayer(room.getSecondUser(), userId)) {
      throw new EntityNotFoundException("Room player not found: " + userId);
    }

    // GAME-13: the readiness flag is persisted through a version claim, so a
    // concurrent move or close cannot be overwritten by a stale write.
    if (this.gameRoomRepository.markReadyClaim(gameRoomId, room.getVersion(), userId).isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Room changed concurrently; retry marking ready");
    }

    GameRoom updated = this.gameRoomRepository.findById(gameRoomId).orElseThrow();
    boolean bothSeated = updated.getFirstUser() != null && updated.getSecondUser() != null;
    if (bothSeated && updated.isFirstUserReady() && updated.isSecondUserReady()) {
      RoomState state = RoomStateMachine.stateOrCreated(updated.getRoomState());
      if (state == RoomState.CREATED) {
        Optional<GameRoom> waiting =
            this.gameRoomRepository.transitionRoomState(
                gameRoomId,
                updated.getVersion(),
                RoomState.CREATED.name(),
                RoomState.WAITING.name(),
                true);
        if (waiting.isPresent()) {
          this.gameRoomRepository.transitionRoomState(
              gameRoomId,
              waiting.get().getVersion(),
              RoomState.WAITING.name(),
              RoomState.READY.name(),
              true);
        }
      } else if (state == RoomState.WAITING) {
        this.gameRoomRepository.transitionRoomState(
            gameRoomId,
            updated.getVersion(),
            RoomState.WAITING.name(),
            RoomState.READY.name(),
            true);
      }
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void closeRoom(String roomId, String username) {

    this.gameRoomRepository
        .findById(roomId)
        .orElseThrow(() -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + roomId));

    // GAME-12: close only while still active - a second close matches nothing
    // and is a no-op, so a match is finalized exactly once.
    if (this.gameRoomRepository.closeRoomIfActive(roomId).isEmpty()) {
      return;
    }

    // Re-read the room (version bumped by the conditional close) so the winner
    // save does not overwrite the bumped version with the stale read.
    GameRoom room = this.gameRoomRepository.findById(roomId).orElseThrow();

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
        DotsAndBoxesBoardMapper.mapBoxes(boxes, room.getFirstUser(), room.getSecondUser());

    List<EdgeDetailsDto> mappedEdges =
        DotsAndBoxesBoardMapper.mapEdges(
            edgesByGame, boxDetailsDtos, room.getFirstUser(), room.getSecondUser());

    GameDetailsDto gameDetailsDto = new GameDetailsDto();
    gameDetailsDto.setGameId(game.getId());
    gameDetailsDto.setWinnerUsername(game.getWinnerUsername());
    gameDetailsDto.setBoxDetails(boxDetailsDtos);
    gameDetailsDto.setEdges(mappedEdges);
    gameDetailsDto.setGameSize(DotsAndBoxesRules.GAME_SIZE);
    gameDetailsDto.setGameVersion(room.getVersion());

    return gameDetailsDto;
  }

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

  private User fetchUser(String userId) {

    try {
      return userServiceClient.findById(userId);
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
  }

  private boolean isPlayer(String playerId, String userId) {

    return playerId != null && playerId.equalsIgnoreCase(userId);
  }
}
