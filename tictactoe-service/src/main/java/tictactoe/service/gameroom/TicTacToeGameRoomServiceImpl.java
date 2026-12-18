package tictactoe.service.gameroom;

import jakarta.persistence.EntityNotFoundException;
import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import tictactoe.dto.TicTacToePlayerDto;
import tictactoe.dto.User;
import tictactoe.model.TicTacToeGame;
import tictactoe.model.TicTacToeGameRoom;
import tictactoe.model.TicTacToeGameUser;
import tictactoe.model.TicTacToeGameUserId;
import tictactoe.repository.gameroom.TicTacToeGameRoomRepository;
import tictactoe.repository.gameuser.TicTacToeGameUserRepository;
import tictactoe.service.game.TicTacToeGameService;
import tictactoe.utils.GameTitle;
import tictactoe.utils.UserServiceException;

/**
 * The persistence operations on the tic-tac-toe game rooms: the rooms and their join rows live in
 * this service's database, and the players are resolved against the user service.
 */
@Service
@Transactional
public class TicTacToeGameRoomServiceImpl implements TicTacToeGameRoomService {

  /**
   * The user-service endpoint resolving a user by id. Wire contract: the api-gateway routes this
   * path; it must not change.
   */
  static final String USER_URL = "http://user-service/api/v1/users/id/{id}";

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
   * The load-balanced template resolving the players against the user service.
   */
  private final RestTemplate restTemplate;

  /**
   * The repository persisting the user-to-game join rows.
   */
  private final TicTacToeGameUserRepository gameUserRepository;

  /**
   * Constructs the room service over the room repository, the game service, the user-service
   * template and the join-row repository.
   *
   * @param gameRoomRepository the repository persisting the rooms
   * @param gameService the service creating and closing the games of the rooms
   * @param restTemplate the template resolving the players against the user service
   * @param gameUserRepository the repository persisting the join rows
   */
  public TicTacToeGameRoomServiceImpl(
      TicTacToeGameRoomRepository gameRoomRepository,
      TicTacToeGameService gameService,
      RestTemplate restTemplate,
      TicTacToeGameUserRepository gameUserRepository) {

    this.gameRoomRepository = gameRoomRepository;
    this.gameService = gameService;
    this.restTemplate = restTemplate;
    this.gameUserRepository = gameUserRepository;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<TicTacToeGameRoom> getAllRooms() {

    return this.gameRoomRepository.findByActiveTrue();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeGameRoom getGameRoom(String gameRoomId) {

    return this.gameRoomRepository.findByGameRoomId(gameRoomId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public TicTacToeGameRoom createTicTacToeGameRoom(String gameRoomName) {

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
  @Override
  public void deleteGameRoom(String gameRoomId) {

    this.gameRoomRepository.deleteById(gameRoomId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void joinGameRoom(TicTacToePlayerDto roomPlayerDto) {

    String playerId = roomPlayerDto.getUserId();

    TicTacToeGameRoom gameRoom = getGameRoom(roomPlayerDto.getGameRoomId());

    User user = this.restTemplate.getForObject(USER_URL, User.class, roomPlayerDto.getUserId());

    boolean alreadyJoined =
        isPlayerInSlot(gameRoom.getFirstUser(), playerId)
            || isPlayerInSlot(gameRoom.getSecondUser(), playerId);
    if (alreadyJoined) {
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

    boolean firstSlotFree = gameRoom.getFirstUser() == null;
    if (firstSlotFree) {
      gameRoom.setFirstUser(user.getUserId());
      return;
    }

    boolean secondSlotFree = gameRoom.getSecondUser() == null;
    if (secondSlotFree) {
      gameRoom.setSecondUser(user.getUserId());
      return;
    }
    // The room is already full: the join row is recorded but no slot is taken.
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void leaveGameRoom(TicTacToePlayerDto roomPlayerDto) {

    String gameRoomId = roomPlayerDto.getGameRoomId();

    TicTacToeGameRoom gameRoom =
        this.gameRoomRepository
            .findById(gameRoomId)
            .orElseThrow(
                () -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + gameRoomId));

    User user;
    try {
      user = this.restTemplate.getForObject(USER_URL, User.class, roomPlayerDto.getUserId());
    } catch (Exception exception) {
      throw new UserServiceException(exception.getMessage());
    }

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
  @Override
  public void updateGameRoom(String roomId, String username) {

    TicTacToeGameRoom room =
        this.gameRoomRepository
            .findById(roomId)
            .orElseThrow(() -> new EntityNotFoundException(GAME_ROOM_NOT_FOUND_MESSAGE + roomId));
    room.setActive(false);

    TicTacToeGame game = this.gameService.getGame(room.getGame().getId());
    game.setWinnerUsername(username);
  }

  /**
   * Checks whether a player occupies a room slot: the slot is taken by the player.
   *
   * @param slotUserId the user id occupying the slot, if any
   * @param playerId the user id of the player to check
   * @return true when the slot is occupied by the player
   */
  private boolean isPlayerInSlot(String slotUserId, String playerId) {

    boolean slotTaken = slotUserId != null;
    boolean samePlayer = slotTaken && slotUserId.equalsIgnoreCase(playerId);
    return samePlayer;
  }

  /**
   * P1 fix: deletes the join row of a leaving player explicitly by composite key. The old leave
   * code called game.getUsers().remove(user) - removing a dto User from a Set of join rows is a
   * type mismatch that is always a no-op, so tictactoe_game_user join rows leaked forever.
   *
   * @param gameRoom the room the player leaves
   * @param user the player leaving
   */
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
