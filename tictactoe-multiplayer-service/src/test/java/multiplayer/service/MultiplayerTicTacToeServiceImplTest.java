package multiplayer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import multiplayer.dto.LobbyDto;
import multiplayer.dto.TicTacToeDto;
import multiplayer.dto.TicTacToeResultDto;
import multiplayer.dto.TicTacToeTryDto;
import multiplayer.model.TicTacToeGameRoom;
import multiplayer.util.TicTacToeServiceException;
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
 * Unit tests for {@link MultiplayerTicTacToeServiceImpl}: game tries are forwarded to the tictactoe
 * game service — lobby-only messages are answered with the room's first user, played tries are
 * posted for a game check — and lobby joins and readiness are assigned to slots by identity.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerTicTacToeServiceImplTest {

  private static final String ROOM_ID = "room-1";

  private static final String FIRST_USER_ID = "first-user";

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

  private static final List<String> BOARD_SQUARES = List.of("square-0", "square-1");

  @Mock private RestTemplate restTemplate;

  @InjectMocks private MultiplayerTicTacToeServiceImpl multiplayerTicTacToeService;

  @Test
  void testProcessGameTryWithoutAMessageAnswersWithTheRoomsFirstUser() {

    TicTacToeGameRoom room = roomWithFirstUser(FIRST_USER_ID);
    TicTacToeDto message = tryMessage(null);
    when(restTemplate.getForObject(
            MultiplayerTicTacToeServiceImpl.ROOM_URL, TicTacToeGameRoom.class, ROOM_ID))
        .thenReturn(room);

    TicTacToeResultDto resultsDto = multiplayerTicTacToeService.processGameTry(ROOM_ID, message);

    verify(restTemplate)
        .getForObject(MultiplayerTicTacToeServiceImpl.ROOM_URL, TicTacToeGameRoom.class, ROOM_ID);
    String senderId = resultsDto.getSenderId();
    assertThat(senderId).isEqualTo(FIRST_USER_ID);
    verifyNoMoreInteractions(restTemplate);
  }

  @Test
  void testProcessGameTryWithAMessagePostsTheTryForACheck() {

    TicTacToeGameRoom room = roomWithFirstUser(FIRST_USER_ID);
    TicTacToeDto message = tryMessage(TRY_MESSAGE);
    TicTacToeResultDto checkResult = decidedCheckResult();
    when(restTemplate.getForObject(
            MultiplayerTicTacToeServiceImpl.ROOM_URL, TicTacToeGameRoom.class, ROOM_ID))
        .thenReturn(room);
    when(restTemplate.postForEntity(
            eq(MultiplayerTicTacToeServiceImpl.CHECK_GAME_URL),
            any(TicTacToeTryDto.class),
            eq(TicTacToeResultDto.class)))
        .thenReturn(ResponseEntity.ok(checkResult));

    TicTacToeResultDto resultsDto = multiplayerTicTacToeService.processGameTry(ROOM_ID, message);

    assertThat(resultsDto).isSameAs(checkResult);

    ArgumentCaptor<TicTacToeTryDto> tryCaptor = ArgumentCaptor.forClass(TicTacToeTryDto.class);
    verify(restTemplate)
        .postForEntity(
            eq(MultiplayerTicTacToeServiceImpl.CHECK_GAME_URL),
            tryCaptor.capture(),
            eq(TicTacToeResultDto.class));
    TicTacToeTryDto postedTry = tryCaptor.getValue();
    assertThat(postedTry.getRoom()).isSameAs(room);
    assertThat(postedTry.getMessage()).isSameAs(message);
  }

  @Test
  void testProcessGameTryWrapsRoomLookupFailuresInAServiceException() {

    RestClientException roomLookupFailure = new RestClientException(FAILURE_MESSAGE);
    when(restTemplate.getForObject(
            MultiplayerTicTacToeServiceImpl.ROOM_URL, TicTacToeGameRoom.class, ROOM_ID))
        .thenThrow(roomLookupFailure);

    assertThatThrownBy(
            () -> multiplayerTicTacToeService.processGameTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(TicTacToeServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testProcessGameTryWrapsCheckFailuresInAServiceException() {

    TicTacToeGameRoom room = roomWithFirstUser(FIRST_USER_ID);
    when(restTemplate.getForObject(
            MultiplayerTicTacToeServiceImpl.ROOM_URL, TicTacToeGameRoom.class, ROOM_ID))
        .thenReturn(room);
    RestClientException checkFailure = new RestClientException(FAILURE_MESSAGE);
    when(restTemplate.postForEntity(
            eq(MultiplayerTicTacToeServiceImpl.CHECK_GAME_URL),
            any(TicTacToeTryDto.class),
            eq(TicTacToeResultDto.class)))
        .thenThrow(checkFailure);

    assertThatThrownBy(
            () -> multiplayerTicTacToeService.processGameTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(TicTacToeServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testJoinTakesTheFirstFreeSlot() {

    LobbyDto message = lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null);

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
    String secondUserUsername = assignedMessage.getSecondUserUsername();
    assertThat(secondUserUsername).isEqualTo(THIRD_USERNAME);
  }

  @Test
  void testJoinWithoutAUsernameIsIgnored() {

    LobbyDto message = lobbyMessage(null, STATUS_JOIN, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
    String secondUserUsername = assignedMessage.getSecondUserUsername();
    assertThat(secondUserUsername).isNull();
  }

  @Test
  void testJoinIsCaseInsensitiveAndStoresTheStatusAsSent() {

    LobbyDto message = lobbyMessage(SENDER_USERNAME, LOWERCASE_JOIN_STATUS, null, null, null, null);

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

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

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
    String secondUserStatus = assignedMessage.getSecondUserStatus();
    assertThat(secondUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testReadyWithoutAUsernameIsIgnored() {

    LobbyDto message = lobbyMessage(null, STATUS_READY, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
  }

  @Test
  void testAnUnknownStatusLeavesTheMessageUnchanged() {

    LobbyDto message =
        lobbyMessage(SENDER_USERNAME, UNKNOWN_STATUS, OTHER_USERNAME, null, STATUS_JOIN, null);

    LobbyDto assignedMessage = multiplayerTicTacToeService.assignLobbySlot(message);

    String firstUserUsername = assignedMessage.getFirstUserUsername();
    assertThat(firstUserUsername).isEqualTo(OTHER_USERNAME);
    String firstUserStatus = assignedMessage.getFirstUserStatus();
    assertThat(firstUserStatus).isEqualTo(STATUS_JOIN);
  }

  /**
   * Builds a lobby message with the sender and the two slot occupants.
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
   * Builds a room carrying the given first user.
   */
  private static TicTacToeGameRoom roomWithFirstUser(String firstUser) {

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setFirstUser(firstUser);
    return room;
  }

  /**
   * Builds a game try carrying the given message payload.
   */
  private static TicTacToeDto tryMessage(String message) {

    TicTacToeDto messageDto = new TicTacToeDto();
    messageDto.setMessage(message);
    return messageDto;
  }

  /**
   * Builds a decided game-check result.
   */
  private static TicTacToeResultDto decidedCheckResult() {

    TicTacToeResultDto resultsDto = new TicTacToeResultDto();
    resultsDto.setWinnerId(WINNER_ID);
    resultsDto.setLoserId(LOSER_ID);
    resultsDto.setSquares(BOARD_SQUARES);
    resultsDto.setTryAgain(true);
    resultsDto.setDraw(true);
    return resultsDto;
  }
}
