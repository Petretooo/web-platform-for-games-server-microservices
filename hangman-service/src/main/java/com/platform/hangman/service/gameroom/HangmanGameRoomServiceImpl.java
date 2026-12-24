package com.platform.hangman.service.gameroom;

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
      throw new EntityNotFoundException("Game room not found: " + gameRoomId);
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

    this.gameRoomRepository.save(room);
    return room;
  }

  @Transactional
  @Override
  public void deleteRoom(String gameRoomId) {

    // The room no longer cascades REMOVE to its games (CODE-04): delete each player's game
    // explicitly first, then the room. The database foreign keys remove the games' symbols,
    // join rows and stats. An unknown room id stays a no-op, as deleteById always was.
    HangmanGameRoom room = this.gameRoomRepository.findByGameRoomId(gameRoomId);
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

    HangmanGameRoom room = gameRoomRepository.findByGameRoomId(gameRoomId);

    if (room == null) {
      throw new EntityNotFoundException("Game room not found: " + gameRoomId);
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

  @Transactional
  @Override
  public void leaveRoom(HangmanPlayerDto roomPlayerDto) {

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

    boolean gameMissing = game == null;
    if (gameMissing) {
      game = this.gameService.createGameWithWord(user, word);
      userStatsService.saveForUser(user, game.getCurrentWord());
      gameStatsService.saveGameStats(game);
      roomUserDto.setGameInfo(game);
      roomUserDto.setUnusedCharacters(
          alphabetService.getUnusedLetters(roomUserDto.getGameInfo().getId()));
    }

    return roomUserDto;
  }
}
