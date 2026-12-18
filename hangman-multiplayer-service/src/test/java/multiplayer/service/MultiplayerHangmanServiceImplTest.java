package multiplayer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import multiplayer.dto.GameRoomDto;
import multiplayer.dto.GameRoomInfoDto;
import multiplayer.dto.GameRoomResultsDto;
import multiplayer.dto.GameRoomTryDto;
import multiplayer.dto.LobbyDto;
import multiplayer.util.HangmanServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Unit tests for {@link MultiplayerHangmanServiceImpl}: game tries are forwarded to the hangman
 * game service — lobby-only messages are answered with an empty result without calling the game
 * service, played tries are posted for a game check — and lobby joins and readiness are assigned
 * to slots by identity.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerHangmanServiceImplTest {

  private static final String ROOM_ID = "room-1";

  private static final String SENDER_USERNAME = "alice";

  private static final String OTHER_USERNAME = "bob";

  private static final String THIRD_USERNAME = "carol";

  private static final String STATUS_JOIN = "JOIN";

  private static final String STATUS_READY = "READY";

  private static final String LOWERCASE_JOIN_STATUS = "join";

  private static final String UNKNOWN_STATUS = "UNKNOWN";

  private static final String TRY_MESSAGE = "played a try";

  private static final String FAILURE_MESSAGE = "game service down";

  private static final String WINNER_ID = "winner-user";

  private static final String LOSER_ID = "loser-user";

  @Mock private RestTemplate restTemplate;

  @InjectMocks private MultiplayerHangmanServiceImpl multiplayerHangmanService;

  @Test
  void testProcessTryWithoutAMessageAnswersWithAnEmptyResultWithoutCallingTheGameService() {

    GameRoomTryDto message = tryMessage(null);

    GameRoomResultsDto resultsDto = multiplayerHangmanService.processTry(ROOM_ID, message);

    assertThat(resultsDto).isNotNull();
    String userOutOfTriesId = resultsDto.getUserOutOfTriesId();
    assertThat(userOutOfTriesId).isNull();
    String winnerId = resultsDto.getWinnerId();
    assertThat(winnerId).isNull();
    String loserId = resultsDto.getLoserId();
    assertThat(loserId).isNull();
    boolean draw = resultsDto.isDraw();
    assertThat(draw).isFalse();
    verifyNoInteractions(restTemplate);
  }

  @Test
  void testProcessTryWithAMessageFetchesTheRoomAndPostsTheTryForACheck() {

    GameRoomInfoDto room = roomInfo();
    GameRoomTryDto message = tryMessage(TRY_MESSAGE);
    GameRoomResultsDto checkResult = decidedCheckResult();
    when(restTemplate.getForEntity(
            MultiplayerHangmanServiceImpl.ROOM_URL, GameRoomInfoDto.class, ROOM_ID))
        .thenReturn(ResponseEntity.ok(room));
    when(restTemplate.postForEntity(
            eq(MultiplayerHangmanServiceImpl.CHECK_GAME_URL),
            any(GameRoomDto.class),
            eq(GameRoomResultsDto.class)))
        .thenReturn(ResponseEntity.ok(checkResult));

    GameRoomResultsDto resultsDto = multiplayerHangmanService.processTry(ROOM_ID, message);

    assertThat(resultsDto).isSameAs(checkResult);

    ArgumentCaptor<GameRoomDto> gameRoomCaptor = ArgumentCaptor.forClass(GameRoomDto.class);
    verify(restTemplate)
        .postForEntity(
            eq(MultiplayerHangmanServiceImpl.CHECK_GAME_URL),
            gameRoomCaptor.capture(),
            eq(GameRoomResultsDto.class));
    GameRoomDto postedGameRoom = gameRoomCaptor.getValue();
    assertThat(postedGameRoom.getGameRoomInfoDto()).isSameAs(room);
    assertThat(postedGameRoom.getGameRoomTryDto()).isSameAs(message);
  }

  @Test
  void testProcessTryWrapsRoomLookupFailuresInAServiceException() {

    RestClientException roomLookupFailure = new RestClientException(FAILURE_MESSAGE);
    when(restTemplate.getForEntity(
            MultiplayerHangmanServiceImpl.ROOM_URL, GameRoomInfoDto.class, ROOM_ID))
        .thenThrow(roomLookupFailure);

    assertThatThrownBy(() -> multiplayerHangmanService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(HangmanServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testProcessTryWrapsCheckFailuresInAServiceException() {

    GameRoomInfoDto room = roomInfo();
    when(restTemplate.getForEntity(
            MultiplayerHangmanServiceImpl.ROOM_URL, GameRoomInfoDto.class, ROOM_ID))
        .thenReturn(ResponseEntity.ok(room));
    RestClientException checkFailure = new RestClientException(FAILURE_MESSAGE);
    when(restTemplate.postForEntity(
            eq(MultiplayerHangmanServiceImpl.CHECK_GAME_URL),
            any(GameRoomDto.class),
            eq(GameRoomResultsDto.class)))
        .thenThrow(checkFailure);

    assertThatThrownBy(() -> multiplayerHangmanService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(HangmanServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testJoinTakesTheFirstFreeSlot() {

    LobbyDto message = lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(SENDER_USERNAME);
    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
    String secondUserUsername = assignedMessage.getSecondUserUsername();
    assertThat(secondUserUsername).isNull();
  }

  @Test
  void testJoinTakesTheSecondSlotWhenTheFirstIsTaken() {

    LobbyDto message =
        lobbyMessage(SENDER_USERNAME, STATUS_JOIN, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String secondUserUsername = assignedMessage.getSecondUserUsername();
    assertThat(secondUserUsername).isEqualTo(SENDER_USERNAME);
    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_JOIN);
    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
  }

  @Test
  void testRejoinRefreshesTheSendersOwnFirstSlot() {

    LobbyDto message =
        lobbyMessage(
            SENDER_USERNAME,
            STATUS_JOIN,
            SENDER_USERNAME,
            OTHER_USERNAME,
            STATUS_READY,
            STATUS_JOIN);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testRejoinRefreshesTheSendersOwnSecondSlot() {

    LobbyDto message =
        lobbyMessage(
            SENDER_USERNAME,
            STATUS_JOIN,
            OTHER_USERNAME,
            SENDER_USERNAME,
            STATUS_JOIN,
            STATUS_READY);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_JOIN);
    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testJoinIsIgnoredWhenTheRoomIsFull() {

    LobbyDto message =
        lobbyMessage(
            SENDER_USERNAME, STATUS_JOIN, OTHER_USERNAME, THIRD_USERNAME, STATUS_JOIN, STATUS_JOIN);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
    String secondUserUsername = assignedMessage.getSecondUserUsername();
    assertThat(secondUserUsername).isEqualTo(THIRD_USERNAME);
  }

  @Test
  void testJoinWithoutAUsernameIsIgnored() {

    LobbyDto message = lobbyMessage(null, STATUS_JOIN, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
    String secondUserUsername = assignedMessage.getSecondUserUsername();
    assertThat(secondUserUsername).isNull();
  }

  @Test
  void testJoinIsCaseInsensitiveAndStoresTheStatusAsSent() {

    LobbyDto message = lobbyMessage(SENDER_USERNAME, LOWERCASE_JOIN_STATUS, null, null, null, null);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(SENDER_USERNAME);
    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(LOWERCASE_JOIN_STATUS);
  }

  @Test
  void testReadyMarksTheSendersFirstSlotAsReady() {

    LobbyDto message =
        lobbyMessage(
            SENDER_USERNAME,
            STATUS_READY,
            SENDER_USERNAME,
            OTHER_USERNAME,
            STATUS_JOIN,
            STATUS_JOIN);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_READY);
    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testReadyMarksTheSendersSecondSlotAsReady() {

    LobbyDto message =
        lobbyMessage(
            OTHER_USERNAME,
            STATUS_READY,
            SENDER_USERNAME,
            OTHER_USERNAME,
            STATUS_JOIN,
            STATUS_JOIN);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_READY);
    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testReadyIsIgnoredWhenTheSenderOccupiesNoSlot() {

    LobbyDto message =
        lobbyMessage(
            SENDER_USERNAME,
            STATUS_READY,
            OTHER_USERNAME,
            THIRD_USERNAME,
            STATUS_JOIN,
            STATUS_JOIN);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testReadyWithoutAUsernameIsIgnored() {

    LobbyDto message = lobbyMessage(null, STATUS_READY, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testAnUnknownStatusLeavesTheMessageUnchanged() {

    LobbyDto message =
        lobbyMessage(SENDER_USERNAME, UNKNOWN_STATUS, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerHangmanService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
  }

  /**
   * Builds a lobby message with the sender and the two slot occupants.
   *
   * @param senderUsername the username of the message's sender
   * @param senderStatus the status the sender requests
   * @param firstUserUsername the username occupying the first slot, if any
   * @param secondUserUsername the username occupying the second slot, if any
   * @param firstUserStatus the status of the first slot's occupant
   * @param secondUserStatus the status of the second slot's occupant
   * @return the lobby message under test
   */
  private static LobbyDto lobbyMessage(
      String senderUsername,
      String senderStatus,
      String firstUserUsername,
      String secondUserUsername,
      String firstUserStatus,
      String secondUserStatus) {

    LobbyDto message = new LobbyDto();
    message.setSenderUsername(senderUsername);
    message.setSenderStatus(senderStatus);
    message.setFirstUserUsername(firstUserUsername);
    message.setSecondUserUsername(secondUserUsername);
    message.setFirstUserStatus(firstUserStatus);
    message.setSecondUserStatus(secondUserStatus);
    return message;
  }

  /**
   * Builds the room state the game service reports for the test room.
   *
   * @return the room state under test
   */
  private static GameRoomInfoDto roomInfo() {

    GameRoomInfoDto room = new GameRoomInfoDto();
    room.setGameRoomId(ROOM_ID);
    return room;
  }

  /**
   * Builds a game try carrying the given message payload.
   *
   * @param message the try payload, null for lobby-only messages
   * @return the game try under test
   */
  private static GameRoomTryDto tryMessage(String message) {

    GameRoomTryDto messageDto = new GameRoomTryDto();
    messageDto.setMessage(message);
    return messageDto;
  }

  /**
   * Builds a decided game-check result.
   *
   * @return the game check result under test
   */
  private static GameRoomResultsDto decidedCheckResult() {

    GameRoomResultsDto resultsDto = new GameRoomResultsDto();
    resultsDto.setWinnerId(WINNER_ID);
    resultsDto.setLoserId(LOSER_ID);
    resultsDto.setDraw(true);
    return resultsDto;
  }
}
