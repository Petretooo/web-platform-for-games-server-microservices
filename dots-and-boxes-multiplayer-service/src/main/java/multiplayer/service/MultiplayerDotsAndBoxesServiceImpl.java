package multiplayer.service;

import multiplayer.dto.DotsAndBoxesDto;
import multiplayer.dto.DotsAndBoxesResultDto;
import multiplayer.dto.DotsAndBoxesTryDto;
import multiplayer.dto.LobbyDto;
import multiplayer.model.GameRoom;
import multiplayer.util.DotsAndBoxesServiceException;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * The multiplayer operations over REST: rooms and game checks live in the dots-and-boxes game
 * service, so this implementation calls it with the shared REST template and applies the lobby
 * slot rules locally.
 */
@Service
public class MultiplayerDotsAndBoxesServiceImpl implements MultiplayerDotsAndBoxesService {

  /**
   * The dots-and-boxes game service endpoint returning one room. Wire contract: must not change.
   */
  static final String ROOM_URL =
      "http://dots-and-boxes-service/api/v1/multiplayer/dotsandboxes/{gameRoomId}";

  /**
   * The dots-and-boxes game service endpoint checking a played try. Wire contract: must not
   * change.
   */
  static final String CHECK_GAME_URL =
      "http://dots-and-boxes-service/api/v1/multiplayer/dotsandboxes/checkgame";

  /**
   * The lobby status a client sends to join a room.
   */
  static final String LOBBY_STATUS_JOIN = "JOIN";

  /**
   * The lobby status a client sends to mark itself ready.
   */
  static final String LOBBY_STATUS_READY = "READY";

  /**
   * The REST template calling the dots-and-boxes game service.
   */
  private final RestTemplate restTemplate;

  /**
   * Constructs the multiplayer service over the REST template calling the game service.
   *
   * @param restTemplate the template calling the dots-and-boxes game service
   */
  public MultiplayerDotsAndBoxesServiceImpl(RestTemplate restTemplate) {
    this.restTemplate = restTemplate;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public DotsAndBoxesResultDto processGameTry(String gameRoomId, DotsAndBoxesDto message) {

    GameRoom room = fetchRoom(gameRoomId);

    boolean tryMessagePresent = message.getMessage() != null;
    if (!tryMessagePresent) {
      return resultWithoutTry(room);
    }

    DotsAndBoxesResultDto resultsDto = postCheckGame(room, message);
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
   * Loads the room of the try from the dots-and-boxes game service.
   *
   * @param gameRoomId the id of the room to load
   * @return the room carrying the current game state
   */
  private GameRoom fetchRoom(String gameRoomId) {

    GameRoom room;
    try {
      room = restTemplate.getForObject(ROOM_URL, GameRoom.class, gameRoomId);
    } catch (Exception exception) {
      throw new DotsAndBoxesServiceException(exception.getMessage());
    }
    return room;
  }

  /**
   * Builds the result answering a lobby-only message: the room's first user receives it back.
   *
   * @param room the room the message was sent to
   * @return the result carrying the first user as sender
   */
  private DotsAndBoxesResultDto resultWithoutTry(GameRoom room) {

    DotsAndBoxesResultDto resultsDto = new DotsAndBoxesResultDto();
    resultsDto.setSenderId(room.getFirstUser());
    return resultsDto;
  }

  /**
   * Posts the try to the dots-and-boxes game service and returns its check result.
   *
   * @param room the room carrying the current game state
   * @param message the try received from a client
   * @return the game check result of the try
   */
  private DotsAndBoxesResultDto postCheckGame(GameRoom room, DotsAndBoxesDto message) {

    DotsAndBoxesTryDto tryDto = new DotsAndBoxesTryDto();
    tryDto.setRoom(room);
    tryDto.setMessage(message);

    DotsAndBoxesResultDto resultsDto;
    try {
      ResponseEntity<DotsAndBoxesResultDto> checkResponse =
          restTemplate.postForEntity(CHECK_GAME_URL, tryDto, DotsAndBoxesResultDto.class);
      resultsDto = checkResponse.getBody();
    } catch (Exception exception) {
      throw new DotsAndBoxesServiceException(exception.getMessage());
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
