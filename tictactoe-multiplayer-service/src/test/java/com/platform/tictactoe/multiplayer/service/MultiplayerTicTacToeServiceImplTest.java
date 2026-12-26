package com.platform.tictactoe.multiplayer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.multiplayer.client.TicTacToeGameServiceClient;
import com.platform.tictactoe.multiplayer.client.UserServiceClient;
import com.platform.tictactoe.multiplayer.dto.LobbyDto;
import com.platform.tictactoe.multiplayer.dto.PlayerCommand;
import com.platform.tictactoe.multiplayer.dto.TicTacToeDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeResultDto;
import com.platform.tictactoe.multiplayer.dto.TicTacToeTryDto;
import com.platform.tictactoe.multiplayer.dto.User;
import com.platform.tictactoe.multiplayer.model.TicTacToeGameRoom;
import com.platform.tictactoe.multiplayer.util.TicTacToeServiceException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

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

  @Mock private TicTacToeGameServiceClient ticTacToeGameServiceClient;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private MultiplayerTicTacToeServiceImpl multiplayerTicTacToeService;

  @Test
  void testProcessGameTryWithoutAMessageAnswersWithTheRoomsFirstUser() {

    TicTacToeGameRoom room = roomWithFirstUser(FIRST_USER_ID);
    TicTacToeDto message = tryMessage(null);
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    TicTacToeResultDto resultsDto = multiplayerTicTacToeService.processTry(ROOM_ID, message);

    verify(ticTacToeGameServiceClient).findRoom(ROOM_ID);
    String senderId = resultsDto.getSenderId();
    assertThat(senderId).isEqualTo(FIRST_USER_ID);
    verifyNoMoreInteractions(ticTacToeGameServiceClient);
  }

  @Test
  void testProcessGameTryWithAMessagePostsTheTryForACheck() {

    TicTacToeGameRoom room = roomWithFirstUser(FIRST_USER_ID);
    TicTacToeDto message = tryMessage(TRY_MESSAGE);
    TicTacToeResultDto checkResult = decidedCheckResult();
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);
    when(ticTacToeGameServiceClient.validateTry(anyString(), any(TicTacToeTryDto.class)))
        .thenReturn(checkResult);

    TicTacToeResultDto resultsDto = multiplayerTicTacToeService.processTry(ROOM_ID, message);

    assertThat(resultsDto).isSameAs(checkResult);

    ArgumentCaptor<TicTacToeTryDto> tryCaptor = ArgumentCaptor.forClass(TicTacToeTryDto.class);
    verify(ticTacToeGameServiceClient).validateTry(anyString(), tryCaptor.capture());
    TicTacToeTryDto postedTry = tryCaptor.getValue();
    assertThat(postedTry.getRoom()).isSameAs(room);
    assertThat(postedTry.getMessage()).isSameAs(message);
  }

  @Test
  void testProcessGameTryWrapsRoomLookupFailuresInAServiceException() {

    RestClientException roomLookupFailure = new RestClientException(FAILURE_MESSAGE);
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenThrow(roomLookupFailure);

    assertThatThrownBy(
            () -> multiplayerTicTacToeService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(TicTacToeServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testProcessGameTryWrapsCheckFailuresInAServiceException() {

    TicTacToeGameRoom room = roomWithFirstUser(FIRST_USER_ID);
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);
    RestClientException checkFailure = new RestClientException(FAILURE_MESSAGE);
    when(ticTacToeGameServiceClient.validateTry(anyString(), any(TicTacToeTryDto.class)))
        .thenThrow(checkFailure);

    assertThatThrownBy(
            () -> multiplayerTicTacToeService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(TicTacToeServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testJoinSeatsTheSenderThroughTheGameServiceAndBroadcastsThePersistedRoom() {

    TicTacToeGameRoom joined = roomWithUsers("user-1", null, false, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(ticTacToeGameServiceClient.joinRoom(ROOM_ID, new PlayerCommand("user-1")))
        .thenReturn(joined);

    LobbyDto assignedMessage =
        multiplayerTicTacToeService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_JOIN);
    assertThat(assignedMessage.getSecondUserUsername()).isNull();
    verify(ticTacToeGameServiceClient).joinRoom(ROOM_ID, new PlayerCommand("user-1"));
  }

  @Test
  void testReadyPersistsReadinessAndBroadcastsTheReReadRoom() {

    TicTacToeGameRoom ready = roomWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(ready);

    LobbyDto assignedMessage =
        multiplayerTicTacToeService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_READY, null, null, null, null));

    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    assertThat(assignedMessage.getSecondUserStatus()).isEqualTo(STATUS_JOIN);
    verify(ticTacToeGameServiceClient).markReady(ROOM_ID, new PlayerCommand("user-1"));
  }

  @Test
  void testUnknownStatusReReadsTheRoomWithoutMutatingIt() {

    TicTacToeGameRoom room = roomWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerTicTacToeService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, UNKNOWN_STATUS, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    verify(ticTacToeGameServiceClient, never()).joinRoom(anyString(), any(PlayerCommand.class));
    verify(ticTacToeGameServiceClient, never()).markReady(anyString(), any(PlayerCommand.class));
  }

  @Test
  void testJoinWithoutAUsernameReReadsTheRoom() {

    TicTacToeGameRoom room = roomWithUsers("user-1", null, false, false);
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerTicTacToeService.assignLobbySlot(
            ROOM_ID, lobbyMessage(null, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    verify(ticTacToeGameServiceClient, never()).joinRoom(anyString(), any(PlayerCommand.class));
  }

  @Test
  void testJoinFailureBroadcastsThePersistedRoomInsteadOfErroring() {

    TicTacToeGameRoom room = roomWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(ticTacToeGameServiceClient.joinRoom(ROOM_ID, new PlayerCommand("user-1")))
        .thenThrow(new RestClientException(FAILURE_MESSAGE));
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerTicTacToeService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    assertThat(assignedMessage.getSecondUserUsername()).isEqualTo(OTHER_USERNAME);
    verify(ticTacToeGameServiceClient).findRoom(ROOM_ID);
  }

  @Test
  void testReadyFailureBroadcastsThePersistedRoomInsteadOfErroring() {

    TicTacToeGameRoom room = roomWithUsers("user-1", "user-2", false, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    org.mockito.Mockito.doThrow(new RestClientException(FAILURE_MESSAGE))
        .when(ticTacToeGameServiceClient)
        .markReady(ROOM_ID, new PlayerCommand("user-1"));
    when(ticTacToeGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerTicTacToeService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_READY, null, null, null, null));

    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_JOIN);
    assertThat(assignedMessage.getSecondUserStatus()).isEqualTo(STATUS_JOIN);
    verify(ticTacToeGameServiceClient).findRoom(ROOM_ID);
  }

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

  private static TicTacToeGameRoom roomWithUsers(
      String firstUser, String secondUser, boolean firstReady, boolean secondReady) {

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setFirstUser(firstUser);
    room.setSecondUser(secondUser);
    room.setFirstUserReady(firstReady);
    room.setSecondUserReady(secondReady);
    return room;
  }

  private static TicTacToeGameRoom roomWithFirstUser(String firstUser) {

    return roomWithUsers(firstUser, null, false, false);
  }

  private static TicTacToeDto tryMessage(String message) {

    TicTacToeDto messageDto = new TicTacToeDto();
    messageDto.setMessage(message);
    return messageDto;
  }

  private static TicTacToeResultDto decidedCheckResult() {

    TicTacToeResultDto resultsDto = new TicTacToeResultDto();
    resultsDto.setWinnerId(WINNER_ID);
    resultsDto.setLoserId(LOSER_ID);
    resultsDto.setTryAgain(true);
    resultsDto.setDraw(true);
    return resultsDto;
  }
}
