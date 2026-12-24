package com.platform.tictactoe.service.gameroom;

import com.platform.common.security.AuthenticatedUser;
import com.platform.tictactoe.client.UserServiceClient;
import com.platform.tictactoe.dto.TicTacToePlayerDto;
import com.platform.tictactoe.dto.User;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.model.TicTacToeGameUser;
import com.platform.tictactoe.model.TicTacToeGameUserId;
import com.platform.tictactoe.repository.gameroom.TicTacToeGameRoomRepository;
import com.platform.tictactoe.repository.gameuser.TicTacToeGameUserRepository;
import com.platform.tictactoe.service.game.TicTacToeGameService;
import com.platform.tictactoe.util.GameTitle;
import com.platform.tictactoe.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.util.HashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

/**
 * The persistence operations on the tic-tac-toe game rooms: the rooms and their join rows live in
 * this service's database, and the players are resolved against the user service.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TicTacToeGameRoomServiceImpl implements TicTacToeGameRoomService {

  /**
   * The symbol the first player of a room plays.
   */
  static final String FIRST_USER_SYMBOL = "X";

  /**
   * The symbol the second player of a room plays.
   */
  static final String SECOND_USER_SYMBOL = "O";

  /**
   * The message of the error raised for an unknown room id.
   */
  private static final String GAME_ROOM_NOT_FOUND_MESSAGE = "Game room not found: ";

  /**
   * The repository persisting the rooms.
   */
  private final TicTacToeGameRoomRepository gameRoomRepository;

  /**
   * The service creating and closing the games of the rooms.
   */
  private final TicTacToeGameService gameService;

  /**
   * The declarative client resolving the players against the user service.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The repository persisting the user-to-game join rows.
   */
  private final TicTacToeGameUserRepository gameUserRepository;

  /**
   * {@inheritDoc}
   */
  @Override
  public List<TicTacToeGameRoom> getAllRooms() {

    return this.gameRoomRepository.findActiveWithGameAndUsers();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeGameRoom getRoom(String gameRoomId) {

    TicTacToeGameRoom room = this.gameRoomRepository.findByGameRoomId(gameRoomId);
    if (room == null) {
      throw new EntityNotFoundException("Game room not found: " + gameRoomId);
    }
    return room;
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public TicTacToeGameRoom createRoom(String gameRoomName) {

    TicTacToeGameRoom gameRoom = new TicTacToeGameRoom();

    gameRoom.setGameRoomName(gameRoomName);
    gameRoom.setGameTitle(GameTitle.TICTACTOE.name());
    gameRoom.setActive(true);
    gameRoom.setFirstUserSymbol(FIRST_USER_SYMBOL);
    gameRoom.setSecondUserSymbol(SECOND_USER_SYMBOL);

    TicTacToeGame game = this.gameService.createGame();
    gameRoom.setGame(game);

    this.gameRoomRepository.save(gameRoom);
    return gameRoom;
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void deleteRoom(String gameRoomId) {

    // The room no longer cascades REMOVE to its game (CODE-04): delete the game explicitly
    // first, then the room. The database foreign key removes the game's join rows. An
    // unknown room id stays a no-op, as deleteById always was.
    TicTacToeGameRoom room = this.gameRoomRepository.findByGameRoomId(gameRoomId);
    if (room != null && room.getGame() != null) {
      this.gameService.deleteGame(room.getGame().getId());
    }
    this.gameRoomRepository.deleteById(gameRoomId);
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void joinRoom(TicTacToePlayerDto roomPlayerDto) {

    String playerId = roomPlayerDto.getUserId();

    TicTacToeGameRoom gameRoom = getRoom(roomPlayerDto.getGameRoomId());

    User user = userServiceClient.findById(roomPlayerDto.getUserId());

    // SEC-01: the body userId must belong to the verified principal.
    AuthenticatedUser.requireUsernameEquals(user.getUsername());

    boolean alreadyJoined =
        isPlayerInSlot(gameRoom.getFirstUser(), playerId)
            || isPlayerInSlot(gameRoom.getSecondUser(), playerId);
    if (alreadyJoined || user == null) {
      return;
    }

    // GAME-04: capacity first - a full room records no join row at all.
    boolean firstSlotFree = gameRoom.getFirstUser() == null;
    boolean secondSlotFree = gameRoom.getSecondUser() == null;
    if (!firstSlotFree && !secondSlotFree) {
      return;
    }

    TicTacToeGame game = gameRoom.getGame();

    TicTacToeGameUserId joinRowId = new TicTacToeGameUserId();
    joinRowId.setGameId(game.getId());
    joinRowId.setUserId(user.getUserId());

    boolean joinRowsMissing = game.getUsers() == null;
    if (joinRowsMissing) {
      game.setUsers(new HashSet<TicTacToeGameUser>());
    }

    gameRoom.getGame().getUsers().add(new TicTacToeGameUser(joinRowId));

    if (firstSlotFree) {
      gameRoom.setFirstUser(user.getUserId());
      return;
    }

    gameRoom.setSecondUser(user.getUserId());
  }

  /**
   * {@inheritDoc}
   */
  @Transactional
  @Override
  public void leaveRoom(TicTacToePlayerDto roomPlayerDto) {

    String gameRoomId = roomPlayerDto.getGameRoomId();

    TicTacToeGameRoom gameRoom =
        this.gameRoomRepository
            .findById(gameRoomId)
            .orElseThrow(
                () -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + gameRoomId));

    User user;
    try {
      user = userServiceClient.findById(roomPlayerDto.getUserId());
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }

    // SEC-01: the body userId must belong to the verified principal.
    AuthenticatedUser.requireUsernameEquals(user.getUsername());

    String playerId = user.getUserId();

    boolean senderIsFirstUser = isPlayerInSlot(gameRoom.getFirstUser(), playerId);
    if (senderIsFirstUser) {
      gameRoom.setFirstUser(null);
      removePlayerFromGame(gameRoom, user);
      return;
    }

    boolean senderIsSecondUser = isPlayerInSlot(gameRoom.getSecondUser(), playerId);
    if (senderIsSecondUser) {
      gameRoom.setSecondUser(null);
      removePlayerFromGame(gameRoom, user);
      return;
    }
    // The sender occupies no slot: there is nothing to remove.
  }

  /**
   * Closes a room by its id: the room is deactivated and its game records the winner's username.
   *
   * @param roomId the id of the room to close
   * @param username the username of the winner, or null for a drawn game
   * @throws EntityNotFoundException when no room matches the id
   */
  @Transactional
  @Override
  public void closeRoom(String roomId, String username) {

    TicTacToeGameRoom room =
        this.gameRoomRepository
            .findById(roomId)
            .orElseThrow(() -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + roomId));
    room.setActive(false);

    TicTacToeGame game = this.gameService.getGame(room.getGame().getId());
    game.setWinnerUsername(username);
  }

  private boolean isPlayerInSlot(String slotUserId, String playerId) {

    boolean slotTaken = slotUserId != null;
    boolean samePlayer = slotTaken && slotUserId.equalsIgnoreCase(playerId);
    return samePlayer;
  }

  private void removePlayerFromGame(TicTacToeGameRoom gameRoom, User user) {

    TicTacToeGame game = gameRoom.getGame();

    boolean gamePresent = game != null;
    boolean gameIdPresent = gamePresent && game.getId() != null;
    boolean userPresent = user != null;
    boolean userIdPresent = userPresent && user.getUserId() != null;
    boolean joinRowResolvable = gameIdPresent && userIdPresent;
    if (!joinRowResolvable) {
      return;
    }

    TicTacToeGameUserId joinRowId = new TicTacToeGameUserId();
    joinRowId.setGameId(game.getId());
    joinRowId.setUserId(user.getUserId());
    this.gameUserRepository.findById(joinRowId).ifPresent(this.gameUserRepository::delete);
  }
}
