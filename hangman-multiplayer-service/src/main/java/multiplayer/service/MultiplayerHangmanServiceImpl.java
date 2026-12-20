package multiplayer.service;

import multiplayer.dto.GameRoomDto;
import multiplayer.dto.GameRoomInfoDto;
import multiplayer.dto.GameRoomResultsDto;
import multiplayer.dto.GameRoomTryDto;
import multiplayer.dto.LobbyDto;
import multiplayer.util.HangmanServiceException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * The multiplayer operations over REST: rooms and game checks live in the hangman game service, so
 * this implementation calls it with the shared REST template and applies the lobby slot rules
 * locally.
 */
@Service
public class MultiplayerHangmanServiceImpl implements MultiplayerHangmanService {

  /**
   * The hangman game service endpoint returning one room. Wire contract: must not change.
   */
  static final String ROOM_URL = "http://hangman-service/api/v1/multiplayer/hangman/{gameRoomId}";

  /**
   * The hangman game service endpoint checking a played try. Wire contract: must not change.
   */
  static final String CHECK_GAME_URL =
      "http://hangman-service/api/v1/multiplayer/hangman/check/game";

  /**
   * The lobby status a client sends to join a room.
   */
  static final String LOBBY_STATUS_JOIN = "JOIN";

  /**
   * The lobby status a client sends to mark itself ready.
   */
  static final String LOBBY_STATUS_READY = "READY";

  /**
   * The REST template calling the hangman game service.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the multiplayer service over the REST template calling the game service.
   *
   * @param restTemplate the template calling the hangman game service
   */
  public MultiplayerHangmanServiceImpl(RestTemplate restTemplate) {
    this.restTemplate = restTemplate;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public GameRoomResultsDto processTry(String gameRoomId, GameRoomTryDto message) {

    boolean tryMessagePresent = message.getMessage() != null;
    if (!tryMessagePresent) {
      // A lobby-only message is answered with an empty result without calling the game service.
      GameRoomResultsDto emptyResults = new GameRoomResultsDto();
      return emptyResults;
    }

    GameRoomInfoDto room = fetchRoom(gameRoomId);

    GameRoomResultsDto resultsDto = postCheckGame(room, message);
    return resultsDto;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public LobbyDto assignLobbySlot(LobbyDto message) {

    String senderStatus = message.getSenderStatus();

    boolean joinRequested = LOBBY_STATUS_JOIN.equalsIgnoreCase(senderStatus);
    if (joinRequested) {
      assignJoinSlot(message);
      return message;
    }

    boolean readyRequested = LOBBY_STATUS_READY.equalsIgnoreCase(senderStatus);
    if (readyRequested) {
      assignReadySlot(message);
    }
    return message;
  }

  /**
   * Loads the room of the try from the hangman game service.
   *
   * @param gameRoomId the id of the room to load
   * @return the room carrying the current game state
   */
  private GameRoomInfoDto fetchRoom(String gameRoomId) {

    GameRoomInfoDto room;
    try {
      ResponseEntity<GameRoomInfoDto> roomResponse =
          restTemplate.getForEntity(ROOM_URL, GameRoomInfoDto.class, gameRoomId);
      room = roomResponse.getBody();
    } catch (Exception exception) {
      throw new HangmanServiceException(exception.getMessage());
    }
    return room;
  }

  /**
   * Posts the try to the hangman game service and returns its check result.
   *
   * @param room the room carrying the current game state
   * @param message the try received from a client
   * @return the game check result of the try
   */
  private GameRoomResultsDto postCheckGame(GameRoomInfoDto room, GameRoomTryDto message) {

    GameRoomDto gameRoomDto = new GameRoomDto();
    gameRoomDto.setGameRoomInfoDto(room);
    gameRoomDto.setGameRoomTryDto(message);

    GameRoomResultsDto resultsDto;
    try {
      ResponseEntity<GameRoomResultsDto> checkResponse =
          restTemplate.postForEntity(CHECK_GAME_URL, gameRoomDto, GameRoomResultsDto.class);
      resultsDto = checkResponse.getBody();
    } catch (Exception exception) {
      throw new HangmanServiceException(exception.getMessage());
    }
    return resultsDto;
  }

  /**
   * Assigns a joining sender to a lobby slot: the sender's own slot is refreshed on re-join, an
   * empty slot is taken, and a join to a full room is ignored.
   *
   * @param message the lobby message carrying the joining sender
   */
  private void assignJoinSlot(LobbyDto message) {

    String senderUsername = message.getSenderUsername();
    boolean senderUsernamePresent = senderUsername != null;
    if (!senderUsernamePresent) {
      return;
    }

    boolean senderIsFirstUser = senderUsername.equalsIgnoreCase(message.getFirstUserUsername());
    if (senderIsFirstUser) {
      // Re-join (e.g. reconnect): refresh the sender's own slot status.
      message.setFirstUserStatus(message.getSenderStatus());
      return;
    }

    boolean senderIsSecondUser = senderUsername.equalsIgnoreCase(message.getSecondUserUsername());
    if (senderIsSecondUser) {
      message.setSecondUserStatus(message.getSenderStatus());
      return;
    }

    boolean firstSlotFree = isSlotFree(message.getFirstUserUsername());
    if (firstSlotFree) {
      message.setFirstUserUsername(senderUsername);
      message.setFirstUserStatus(message.getSenderStatus());
      return;
    }

    boolean secondSlotFree = isSlotFree(message.getSecondUserUsername());
    if (secondSlotFree) {
      message.setSecondUserUsername(senderUsername);
      message.setSecondUserStatus(message.getSenderStatus());
      return;
    }
    // The room is already full: the join is ignored.
  }

  /**
   * Marks a ready sender's lobby slot as ready; a sender occupying no slot cannot mark readiness.
   *
   * @param message the lobby message carrying the ready sender
   */
  private void assignReadySlot(LobbyDto message) {

    String senderUsername = message.getSenderUsername();
    boolean senderUsernamePresent = senderUsername != null;
    if (!senderUsernamePresent) {
      return;
    }

    boolean senderIsFirstUser = senderUsername.equalsIgnoreCase(message.getFirstUserUsername());
    if (senderIsFirstUser) {
      message.setFirstUserStatus(message.getSenderStatus());
      return;
    }

    boolean senderIsSecondUser = senderUsername.equalsIgnoreCase(message.getSecondUserUsername());
    if (senderIsSecondUser) {
      message.setSecondUserStatus(message.getSenderStatus());
    }
  }

  /**
   * Checks whether a lobby slot is free: its username is absent or blank.
   *
   * @param slotUsername the username currently occupying the slot, if any
   * @return true when the slot can take a joining sender
   */
  private boolean isSlotFree(String slotUsername) {

    boolean slotUsernameAbsent = slotUsername == null;
    boolean slotBlank = !slotUsernameAbsent && slotUsername.isBlank();
    return slotUsernameAbsent || slotBlank;
  }
}
