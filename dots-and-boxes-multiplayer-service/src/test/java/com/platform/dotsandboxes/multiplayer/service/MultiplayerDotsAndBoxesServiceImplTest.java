package com.platform.dotsandboxes.multiplayer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.multiplayer.client.DotsAndBoxesGameServiceClient;
import com.platform.dotsandboxes.multiplayer.client.UserServiceClient;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.multiplayer.dto.DotsAndBoxesTryDto;
import com.platform.dotsandboxes.multiplayer.dto.LobbyDto;
import com.platform.dotsandboxes.multiplayer.dto.PlayerCommand;
import com.platform.dotsandboxes.multiplayer.dto.User;
import com.platform.dotsandboxes.multiplayer.model.GameRoom;
import com.platform.dotsandboxes.multiplayer.util.DotsAndBoxesServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

/**
 * Unit tests for {@link MultiplayerDotsAndBoxesServiceImpl}: game tries are forwarded to the
 * dots-and-boxes game service — lobby-only messages are answered with the room's first user,
 * played tries are posted for a game check — and lobby joins and readiness are assigned to slots
 * by identity.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerDotsAndBoxesServiceImplTest {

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

  @Mock private DotsAndBoxesGameServiceClient dotsAndBoxesGameServiceClient;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private MultiplayerDotsAndBoxesServiceImpl multiplayerDotsAndBoxesService;

  @Test
  void testProcessGameTryWithoutAMessageAnswersWithTheRoomsFirstUser() {

    GameRoom room = roomWithFirstUser(FIRST_USER_ID);
    DotsAndBoxesDto message = tryMessage(null);
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    DotsAndBoxesResultDto resultsDto = multiplayerDotsAndBoxesService.processTry(ROOM_ID, message);

    verify(dotsAndBoxesGameServiceClient).findRoom(ROOM_ID);
    String senderId = resultsDto.getSenderId();
    assertThat(senderId).isEqualTo(FIRST_USER_ID);
    verifyNoMoreInteractions(dotsAndBoxesGameServiceClient);
  }

  @Test
  void testProcessGameTryWithAMessagePostsTheTryForACheck() {

    GameRoom room = roomWithFirstUser(FIRST_USER_ID);
    DotsAndBoxesDto message = tryMessage(TRY_MESSAGE);
    DotsAndBoxesResultDto checkResult = decidedCheckResult();
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);
    when(dotsAndBoxesGameServiceClient.validateTry(anyString(), any(DotsAndBoxesTryDto.class)))
        .thenReturn(checkResult);

    DotsAndBoxesResultDto resultsDto = multiplayerDotsAndBoxesService.processTry(ROOM_ID, message);

    assertThat(resultsDto).isSameAs(checkResult);

    ArgumentCaptor<DotsAndBoxesTryDto> tryCaptor =
        ArgumentCaptor.forClass(DotsAndBoxesTryDto.class);
    verify(dotsAndBoxesGameServiceClient).validateTry(anyString(), tryCaptor.capture());
    DotsAndBoxesTryDto postedTry = tryCaptor.getValue();
    assertThat(postedTry.getRoom()).isSameAs(room);
    assertThat(postedTry.getMessage()).isSameAs(message);
  }

  @Test
  void testProcessGameTryWrapsRoomLookupFailuresInAServiceException() {

    RestClientException roomLookupFailure = new RestClientException(FAILURE_MESSAGE);
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenThrow(roomLookupFailure);

    assertThatThrownBy(
            () -> multiplayerDotsAndBoxesService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(DotsAndBoxesServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testProcessGameTryWrapsCheckFailuresInAServiceException() {

    GameRoom room = roomWithFirstUser(FIRST_USER_ID);
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);
    RestClientException checkFailure = new RestClientException(FAILURE_MESSAGE);
    when(dotsAndBoxesGameServiceClient.validateTry(anyString(), any(DotsAndBoxesTryDto.class)))
        .thenThrow(checkFailure);

    assertThatThrownBy(
            () -> multiplayerDotsAndBoxesService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(DotsAndBoxesServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testJoinSeatsTheSenderThroughTheGameServiceAndBroadcastsThePersistedRoom() {

    GameRoom joined = roomWithUsers("user-1", null, false, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(dotsAndBoxesGameServiceClient.joinRoom(ROOM_ID, new PlayerCommand("user-1")))
        .thenReturn(joined);

    LobbyDto assignedMessage =
        multiplayerDotsAndBoxesService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_JOIN);
    assertThat(assignedMessage.getSecondUserUsername()).isNull();
    verify(dotsAndBoxesGameServiceClient).joinRoom(ROOM_ID, new PlayerCommand("user-1"));
  }

  @Test
  void testReadyPersistsReadinessAndBroadcastsTheReReadRoom() {

    GameRoom ready = roomWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(ready);

    LobbyDto assignedMessage =
        multiplayerDotsAndBoxesService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_READY, null, null, null, null));

    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    assertThat(assignedMessage.getSecondUserStatus()).isEqualTo(STATUS_JOIN);
    verify(dotsAndBoxesGameServiceClient).markReady(ROOM_ID, new PlayerCommand("user-1"));
  }

  @Test
  void testUnknownStatusReReadsTheRoomWithoutMutatingIt() {

    GameRoom room = roomWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerDotsAndBoxesService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, UNKNOWN_STATUS, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    verify(dotsAndBoxesGameServiceClient, never()).joinRoom(anyString(), any(PlayerCommand.class));
    verify(dotsAndBoxesGameServiceClient, never()).markReady(anyString(), any(PlayerCommand.class));
  }

  @Test
  void testJoinWithoutAUsernameReReadsTheRoom() {

    GameRoom room = roomWithUsers("user-1", null, false, false);
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerDotsAndBoxesService.assignLobbySlot(
            ROOM_ID, lobbyMessage(null, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    verify(dotsAndBoxesGameServiceClient, never()).joinRoom(anyString(), any(PlayerCommand.class));
  }

  @Test
  void testJoinFailureBroadcastsThePersistedRoomInsteadOfErroring() {

    GameRoom room = roomWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(dotsAndBoxesGameServiceClient.joinRoom(ROOM_ID, new PlayerCommand("user-1")))
        .thenThrow(new RestClientException(FAILURE_MESSAGE));
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerDotsAndBoxesService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    assertThat(assignedMessage.getSecondUserUsername()).isEqualTo(OTHER_USERNAME);
    verify(dotsAndBoxesGameServiceClient).findRoom(ROOM_ID);
  }

  @Test
  void testReadyFailureBroadcastsThePersistedRoomInsteadOfErroring() {

    GameRoom room = roomWithUsers("user-1", "user-2", false, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    org.mockito.Mockito.doThrow(new RestClientException(FAILURE_MESSAGE))
        .when(dotsAndBoxesGameServiceClient)
        .markReady(ROOM_ID, new PlayerCommand("user-1"));
    when(dotsAndBoxesGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerDotsAndBoxesService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_READY, null, null, null, null));

    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_JOIN);
    assertThat(assignedMessage.getSecondUserStatus()).isEqualTo(STATUS_JOIN);
    verify(dotsAndBoxesGameServiceClient).findRoom(ROOM_ID);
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

  private static GameRoom roomWithUsers(
      String firstUser, String secondUser, boolean firstReady, boolean secondReady) {

    GameRoom room = new GameRoom();
    room.setFirstUser(firstUser);
    room.setSecondUser(secondUser);
    room.setFirstUserReady(firstReady);
    room.setSecondUserReady(secondReady);
    return room;
  }

  private static GameRoom roomWithFirstUser(String firstUser) {

    return roomWithUsers(firstUser, null, false, false);
  }

  private static DotsAndBoxesDto tryMessage(String message) {

    DotsAndBoxesDto messageDto = new DotsAndBoxesDto();
    messageDto.setMessage(message);
    return messageDto;
  }

  private static DotsAndBoxesResultDto decidedCheckResult() {

    DotsAndBoxesResultDto resultsDto = new DotsAndBoxesResultDto();
    resultsDto.setWinnerId(WINNER_ID);
    resultsDto.setLoserId(LOSER_ID);
    resultsDto.setTryAgain(true);
    resultsDto.setDraw(true);
    return resultsDto;
  }
}
