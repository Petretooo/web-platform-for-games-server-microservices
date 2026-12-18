package hangman.service.gameroom;

import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomPlayerDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.model.HangmanGame;
import hangman.model.HangmanGameRoom;
import hangman.repository.gameroom.HangmanGameRoomRepository;
import hangman.service.alphabet.AlphabetService;
import hangman.service.game.HangmanGameService;
import hangman.service.gamestats.GameStatsService;
import hangman.service.userstats.UserStatsService;
import hangman.service.word.WordService;
import hangman.util.GameTitle;
import hangman.util.UserServiceException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

/**
 * The logic of the multiplayer hangman rooms: rooms are opened with a random word from the pool,
 * both players are resolved from the user service, and every player owns one game created from
 * the room's word when the room state is mapped for the wire.
 *
 * <p>Known quirks (preserved on purpose): {@link #getGameRoomInfo(String)} throws a bare
 * {@link NullPointerException} for unknown rooms, {@link #addSecondPlayer(String, String)}
 * unwraps the room lookup with {@link Optional#get()} without checking it, and
 * {@link #mapGameRoomToDto(HangmanGameRoom)} sets the room id twice (an idempotent leftover kept
 * as-is). Fixing any of them would change the error behavior, so they are reported instead.
 */
@Service
@Transactional
public class HangmanGameRoomServiceImpl implements HangmanGameRoomService {

  /**
   * The user-service URL resolving a player by database id. Hardcoded service URL kept
   * byte-identical (reported).
   */
  static final String USER_SERVICE_URL_BY_ID = "http://user-service/api/v1/users/id/{id}";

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
  private final RestTemplate restTemplate;

  /**
   * The service managing the game stats.
   */
  private final GameStatsService gameStatsService;

  /**
   * Constructs the service over the room repository and the user stats, game, alphabet, word,
   * user template and stats services.
   *
   * @param gameRoomRepository the repository persisting the rooms
   * @param userStatsService the service updating the per-user stats
   * @param gameService the service managing the hangman games inside the rooms
   * @param alphabetService the service managing the per-game alphabets
   * @param wordService the service generating the random words of the pool
   * @param restTemplate the template used to resolve users by database id
   * @param gameStatsService the service managing the game stats
   */
  public HangmanGameRoomServiceImpl(
      HangmanGameRoomRepository gameRoomRepository,
      UserStatsService userStatsService,
      HangmanGameService gameService,
      AlphabetService alphabetService,
      WordService wordService,
      RestTemplate restTemplate,
      GameStatsService gameStatsService) {

    this.gameRoomRepository = gameRoomRepository;
    this.userStatsService = userStatsService;
    this.gameService = gameService;
    this.alphabetService = alphabetService;
    this.wordService = wordService;
    this.restTemplate = restTemplate;
    this.gameStatsService = gameStatsService;
  }

  @Override
  public List<HangmanGameRoom> getAllRooms() {

    return this.gameRoomRepository.findByActiveTrue();
  }

  @Override
  public HangmanGameRoom getGameRoom(String gameRoomId) {

    return gameRoomRepository.findByGameRoomId(gameRoomId);
  }

  @Override
  public HangmanGameRoom createHangmanGameRoom(String gameRoomName) {

    HangmanGameRoom room = new HangmanGameRoom();
    room.setGameRoomName(gameRoomName);
    room.setGameTitle(GameTitle.HANGMAN.name());
    room.setWord(wordService.randomWordGenerator().getWordName());
    room.setActive(true);

    this.gameRoomRepository.save(room);
    return room;
  }

  @Override
  public void deleteGameRoom(String gameRoomId) {

    this.gameRoomRepository.deleteById(gameRoomId);
  }

  @Override
  public boolean addSecondPlayer(String gameRoomId, String secondPlayerId) {

    Optional<HangmanGameRoom> roomOptional = this.gameRoomRepository.findById(gameRoomId);
    HangmanGameRoom room = roomOptional.get();

    User user = fetchUserById(secondPlayerId);

    boolean roomAndUserPresent = room != null && user != null;
    if (roomAndUserPresent) {
      room.setSecondUserId(secondPlayerId);
      return true;
    }

    return false;
  }

  @Override
  public GameRoomInfoDto getGameRoomInfo(String gameRoomId) {

    HangmanGameRoom room = gameRoomRepository.findByGameRoomId(gameRoomId);

    if (room == null) {
      throw new NullPointerException();
    }

    GameRoomInfoDto roomDto = mapGameRoomToDto(room);

    return roomDto;
  }

  @Override
  public GameRoomInfoDto mapGameRoomToDto(HangmanGameRoom room) {

    GameRoomInfoDto dto = new GameRoomInfoDto();
    dto.setGameRoomId(room.getGameRoomId());
    dto.setGameRoomName(room.getGameRoomName());
    dto.setGameTitle(room.getGameTitle());
    dto.setWord(room.getWord());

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

  @Override
  public GameRoomInfoDto makeTry(String gameRoomId, GameRoomTryDto message) {

    GameRoomInfoDto roomInfo = getGameRoomInfo(gameRoomId);

    RoomUserDto userDto =
        Arrays.asList(roomInfo.getFirstUser(), roomInfo.getSecondUser()).stream()
            .filter(user -> user.getUserId().equalsIgnoreCase(message.getUserId()))
            .findFirst()
            .get();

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
  public void changeGameForUser(RoomUserDto roomUserDto, String letter) {

    this.gameService.enterCharacter(roomUserDto.getGameInfo().getId(), letter);
    roomUserDto.setUnusedCharacters(
        this.alphabetService.getUnusedCharacters(roomUserDto.getGameInfo().getId()));
  }

  @Override
  public void joinGameRoom(GameRoomPlayerDto roomPlayerDto) {

    HangmanGameRoom room = this.gameRoomRepository.findByGameRoomId(roomPlayerDto.getGameRoomId());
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

    if (room.getFirstUserId() == null) {
      room.setFirstUser(user);
      room.setFirstUserId(user.getUserId());
    } else if (room.getSecondUserId() == null) {
      room.setSecondUser(user);
      room.setSecondUserId(user.getUserId());
    }
  }

  @Override
  public void leaveGameRoom(GameRoomPlayerDto roomPlayerDto) {

    HangmanGameRoom room = this.gameRoomRepository.findByGameRoomId(roomPlayerDto.getGameRoomId());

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
    if (leavingFirst) {
      room.setFirstUserId(null);
      return;
    }

    boolean leavingSecond =
        secondUser != null && secondUserId.equalsIgnoreCase(roomPlayerDto.getUserId());
    if (leavingSecond) {
      room.setSecondUserId(null);
    }
  }

  private User fetchUserById(String userId) {

    try {
      return restTemplate.getForObject(USER_SERVICE_URL_BY_ID, User.class, userId);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
    }
  }

  private RoomUserDto mapUserToDto(User user, HangmanGame game, String word) {

    RoomUserDto roomUserDto = new RoomUserDto();
    roomUserDto.setUserId(user.getUserId());
    roomUserDto.setUserTurn(false);
    roomUserDto.setGameInfo(game);

    boolean gameMissing = game == null;
    if (gameMissing) {
      game = this.gameService.createGameWithWord(user, word);
      userStatsService.save(user, game.getCurrentWord());
      gameStatsService.saveGameStats(game);
      roomUserDto.setGameInfo(game);
      roomUserDto.setUnusedCharacters(
          alphabetService.getUnusedCharacters(roomUserDto.getGameInfo().getId()));
    }

    return roomUserDto;
  }
}
