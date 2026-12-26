package com.platform.hangman.service.gameroom;

import com.platform.common.room.RoomState;
import com.platform.common.room.RoomStateMachine;
import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.HangmanPlayerDto;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.User;
import com.platform.hangman.model.HangmanGame;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.repository.gameroom.HangmanGameRoomRepository;
import com.platform.hangman.service.alphabet.AlphabetService;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gamestats.GameStatsService;
import com.platform.hangman.service.userstats.UserStatsService;
import com.platform.hangman.service.word.WordService;
import com.platform.hangman.util.GameTitle;
import com.platform.hangman.util.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

/**
 * The logic of the multiplayer hangman rooms: rooms are opened with a random word from the pool,
 * both players are resolved from the user service, and every player owns one game created from
 * the room's word when the room state is mapped for the wire.
 *
 * <p>Unknown rooms and unknown room players are a 404 via {@link EntityNotFoundException}
 * (API-03).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class HangmanGameRoomServiceImpl implements HangmanGameRoomService {

  /** Prefix of the not-found message for a missing game room. */
  private static final String ROOM_NOT_FOUND_PREFIX = "Game room not found: ";

  /**
   * The repository persisting the rooms.
   */
  private final HangmanGameRoomRepository gameRoomRepository;

  /**
   * The service updating the per-user stats.
   */
  private final UserStatsService userStatsService;

  /**
   * The service managing the hangman games inside the rooms.
   */
  private final HangmanGameService gameService;

  /**
   * The service managing the per-game alphabets.
   */
  private final AlphabetService alphabetService;

  /**
   * The service generating the random words of the pool.
   */
  private final WordService wordService;

  /**
   * The template used to resolve users by database id.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The service managing the game stats.
   */
  private final GameStatsService gameStatsService;

  @Override
  public List<HangmanGameRoom> getAllRooms() {

    return this.gameRoomRepository.findActiveWithGames();
  }

  @Override
  public HangmanGameRoom getRoom(String gameRoomId) {

    HangmanGameRoom room = gameRoomRepository.findByGameRoomId(gameRoomId);
    if (room == null) {
      throw new EntityNotFoundException(ROOM_NOT_FOUND_PREFIX + gameRoomId);
    }
    return room;
  }

  @Transactional
  @Override
  public HangmanGameRoom getRoomForUpdate(String gameRoomId) {

    HangmanGameRoom room = gameRoomRepository.findByGameRoomIdForUpdate(gameRoomId);
    if (room == null) {
      throw new EntityNotFoundException(ROOM_NOT_FOUND_PREFIX + gameRoomId);
    }
    return room;
  }

  @Transactional
  @Override
  public HangmanGameRoom createRoom(String gameRoomName) {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomName(gameRoomName);
    room.setGameTitle(GameTitle.HANGMAN.name());
    room.setWord(wordService.generateRandomWord().getWordName());
    room.setActive(true);
    room.setRoomState(RoomState.CREATED);

    this.gameRoomRepository.save(room);
    return room;
  }

  @Transactional
  @Override
  public void deleteRoom(String gameRoomId) {

    // The room no longer cascades REMOVE to its games (CODE-04): delete each player's game
    // explicitly first, then the room. The database foreign keys remove the games' symbols,
    // join rows and stats. An unknown room id stays a no-op, as deleteById always was. The
    // locked load (GAME-11) keeps a join or try from racing the delete.
    HangmanGameRoom room = this.gameRoomRepository.findByGameRoomIdForUpdate(gameRoomId);
    if (room != null) {
      if (room.getFirstUserGame() != null) {
        this.gameService.deleteGame(room.getFirstUserGame().getId());
      }
      if (room.getSecondUserGame() != null) {
        this.gameService.deleteGame(room.getSecondUserGame().getId());
      }
    }
    this.gameRoomRepository.deleteById(gameRoomId);
  }

  @Transactional
  @Override
  public GameRoomInfoDto getRoomInfo(String gameRoomId) {

    // GAME-11: lock the room - mapping a room lazily creates player games and stats, so
    // concurrent reads must not create the same player's game twice.
    HangmanGameRoom room = gameRoomRepository.findByGameRoomIdForUpdate(gameRoomId);

    if (room == null) {
      throw new EntityNotFoundException(ROOM_NOT_FOUND_PREFIX + gameRoomId);
    }

    GameRoomInfoDto roomDto = toGameRoomInfoDto(room);

    return roomDto;
  }

  @Transactional
  @Override
  public GameRoomInfoDto toGameRoomInfoDto(HangmanGameRoom room) {

    GameRoomInfoDto dto = new GameRoomInfoDto();
    dto.setGameRoomId(room.getGameRoomId());
    dto.setGameRoomName(room.getGameRoomName());
    dto.setGameTitle(room.getGameTitle());
    dto.setWord(room.getWord());
    dto.setRoomState(RoomStateMachine.stateOrCreated(room.getRoomState()));
    dto.setFirstUserReady(room.isFirstUserReady());
    dto.setSecondUserReady(room.isSecondUserReady());
    dto.setGameVersion(room.getVersion());

    String firstUserId = room.getFirstUserId();
    if (firstUserId != null) {

      User user = fetchUserById(firstUserId);

      dto.setFirstUser(mapUserToDto(user, room.getFirstUserGame(), room.getWord()));
      room.setFirstUserGame(dto.getFirstUser().getGameInfo());
    }

    String secondUserId = room.getSecondUserId();
    if (secondUserId != null) {

      User user = fetchUserById(secondUserId);

      dto.setSecondUser(mapUserToDto(user, room.getSecondUserGame(), room.getWord()));
      room.setSecondUserGame(dto.getSecondUser().getGameInfo());
    }

    return dto;
  }

  @Transactional
  @Override
  public GameRoomInfoDto recordTry(String gameRoomId, GameRoomTryDto message) {

    GameRoomInfoDto roomInfo = getRoomInfo(gameRoomId);

    RoomUserDto userDto =
        Arrays.asList(roomInfo.getFirstUser(), roomInfo.getSecondUser()).stream()
            .filter(user -> user.getUserId().equalsIgnoreCase(message.getUserId()))
            .findFirst()
            .orElseThrow(
                () -> new EntityNotFoundException("Room player not found: " + message.getUserId()));

    changeGameForUser(userDto, message.getMessage());

    return roomInfo;
  }

  /**
   * Records one letter inside the game of the room player and refreshes the player's unused
   * letters. Kept public on the implementation because the tests call it directly.
   *
   * @param roomUserDto the room player whose game is tried on
   * @param letter the letter entered into the game
   */
  @Transactional
  public void changeGameForUser(RoomUserDto roomUserDto, String letter) {

    this.gameService.submitLetter(roomUserDto.getGameInfo().getId(), letter);
    roomUserDto.setUnusedCharacters(
        this.alphabetService.getUnusedLetters(roomUserDto.getGameInfo().getId()));
  }

  @Transactional
  @Override
  public void joinRoom(HangmanPlayerDto roomPlayerDto) {

    // GAME-11: lock the room first, so two concurrent joins cannot both see a free slot
    // and overfill the room.
    HangmanGameRoom room =
        this.gameRoomRepository.findByGameRoomIdForUpdate(roomPlayerDto.getGameRoomId());
    User user = fetchUserById(roomPlayerDto.getUserId());

    List<String> userIds = Arrays.asList(room.getFirstUserId(), room.getSecondUserId());

    for (String currentUserId : userIds) {

      // A freshly created room has no players yet; skip empty slots instead of calling
      // user-service with a null id (which would abort the whole join).
      boolean slotEmpty = currentUserId == null;
      if (slotEmpty) {
        continue;
      }

      User currentUser = fetchUserById(currentUserId);

      boolean alreadyInRoom =
          currentUser != null
              && currentUser.getUserId().equalsIgnoreCase(roomPlayerDto.getUserId());
      if (alreadyInRoom) {
        return;
      }
    }

    if (RoomStateMachine.isTerminal(RoomStateMachine.stateOrCreated(room.getRoomState()))) {
      return;
    }

    if (room.getFirstUserId() == null) {
      room.setFirstUser(user);
      room.setFirstUserId(user.getUserId());
      room.setFirstUserReady(false);
    } else if (room.getSecondUserId() == null) {
      room.setSecondUser(user);
      room.setSecondUserId(user.getUserId());
      room.setSecondUserReady(false);
    } else {
      return;
    }

    // GAME-13: a newly seated player moves CREATED -> WAITING (or demotes a
    // READY room back to WAITING until both players are ready again).
    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    if (current == RoomState.CREATED || current == RoomState.READY) {
      room.setRoomState(RoomStateMachine.transition(current, RoomState.WAITING));
    }
    room.setActive(RoomStateMachine.isActive(room.getRoomState()));
  }

  @Transactional
  @Override
  public void leaveRoom(HangmanPlayerDto roomPlayerDto) {

    // GAME-11: lock the room first, so a leave cannot race a join on the same slot.
    HangmanGameRoom room =
        this.gameRoomRepository.findByGameRoomIdForUpdate(roomPlayerDto.getGameRoomId());

    String firstUserId = room.getFirstUserId();
    User firstUser = null;

    if (firstUserId != null) {
      firstUser = fetchUserById(firstUserId);
    }

    String secondUserId = room.getSecondUserId();
    User secondUser = null;

    if (secondUserId != null) {
      secondUser = fetchUserById(secondUserId);
    }

    boolean leavingFirst =
        firstUser != null && firstUserId.equalsIgnoreCase(roomPlayerDto.getUserId());
    boolean leavingSecond =
        secondUser != null && secondUserId.equalsIgnoreCase(roomPlayerDto.getUserId());
    if (!leavingFirst && !leavingSecond) {
      return;
    }
    if (leavingFirst) {
      room.setFirstUserId(null);
      room.setFirstUserReady(false);
    } else {
      room.setSecondUserId(null);
      room.setSecondUserReady(false);
    }

    // GAME-13: leaving mid-game abandons the room; leaving the last seated
    // player before the game starts expires it; otherwise a READY room
    // falls back to WAITING.
    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    boolean roomEmpty = room.getFirstUserId() == null && room.getSecondUserId() == null;
    if (current == RoomState.RUNNING) {
      room.setRoomState(RoomStateMachine.transition(current, RoomState.ABANDONED));
    } else if (roomEmpty && (current == RoomState.CREATED || current == RoomState.WAITING)) {
      room.setRoomState(RoomStateMachine.transition(current, RoomState.EXPIRED));
    } else if (current == RoomState.READY) {
      room.setRoomState(RoomStateMachine.transition(current, RoomState.WAITING));
    }
    room.setActive(RoomStateMachine.isActive(room.getRoomState()));
  }

  @Transactional
  @Override
  public void markReady(String gameRoomId, String userId) {

    HangmanGameRoom room = this.gameRoomRepository.findByGameRoomIdForUpdate(gameRoomId);
    if (room == null) {
      throw new EntityNotFoundException(ROOM_NOT_FOUND_PREFIX + gameRoomId);
    }
    RoomState current = RoomStateMachine.stateOrCreated(room.getRoomState());
    if (RoomStateMachine.isTerminal(current)) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.CONFLICT,
          "Room is terminal (" + current + ") and cannot accept readiness");
    }
    boolean isFirst = userId != null && userId.equalsIgnoreCase(room.getFirstUserId());
    boolean isSecond = userId != null && userId.equalsIgnoreCase(room.getSecondUserId());
    if (!isFirst && !isSecond) {
      throw new EntityNotFoundException("Room player not found: " + userId);
    }
    if (isFirst) {
      room.setFirstUserReady(true);
    } else {
      room.setSecondUserReady(true);
    }
    boolean bothSeated = room.getFirstUserId() != null && room.getSecondUserId() != null;
    if (bothSeated && room.isFirstUserReady() && room.isSecondUserReady()) {
      if (current == RoomState.CREATED) {
        room.setRoomState(RoomStateMachine.transition(current, RoomState.WAITING));
        room.setRoomState(RoomStateMachine.transition(RoomState.WAITING, RoomState.READY));
      } else if (current == RoomState.WAITING) {
        room.setRoomState(RoomStateMachine.transition(current, RoomState.READY));
      }
    }
    room.setActive(RoomStateMachine.isActive(room.getRoomState()));
  }

  private User fetchUserById(String userId) {

    try {
      return userServiceClient.findById(userId);
    } catch (RestClientException e) {
      throw new UserServiceException(e.getMessage(), e);
    }
  }

  private RoomUserDto mapUserToDto(User user, HangmanGame game, String word) {

    RoomUserDto roomUserDto = new RoomUserDto();
    roomUserDto.setUserId(user.getUserId());
    roomUserDto.setUserTurn(false);
    roomUserDto.setGameInfo(game);

    if (game == null) {
      HangmanGame createdGame = this.gameService.createGameWithWord(user, word);
      userStatsService.saveForUser(user, createdGame.getCurrentWord());
      gameStatsService.saveGameStats(createdGame);
      roomUserDto.setGameInfo(createdGame);
      roomUserDto.setUnusedCharacters(alphabetService.getUnusedLetters(createdGame.getId()));
    }

    return roomUserDto;
  }
}
