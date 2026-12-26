package com.platform.hangman.multiplayer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.hangman.multiplayer.client.HangmanGameServiceClient;
import com.platform.hangman.multiplayer.client.UserServiceClient;
import com.platform.hangman.multiplayer.dto.GameRoomDto;
import com.platform.hangman.multiplayer.dto.GameRoomInfoDto;
import com.platform.hangman.multiplayer.dto.GameRoomResultsDto;
import com.platform.hangman.multiplayer.dto.GameRoomTryDto;
import com.platform.hangman.multiplayer.dto.LobbyDto;
import com.platform.hangman.multiplayer.dto.PlayerCommand;
import com.platform.hangman.multiplayer.dto.RoomUserDto;
import com.platform.hangman.multiplayer.dto.User;
import com.platform.hangman.multiplayer.util.HangmanServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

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

  @Mock private HangmanGameServiceClient hangmanGameServiceClient;

  @Mock private UserServiceClient userServiceClient;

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
    verifyNoInteractions(hangmanGameServiceClient);
  }

  @Test
  void testProcessTryWithAMessageFetchesTheRoomAndPostsTheTryForACheck() {

    GameRoomInfoDto room = roomInfo();
    GameRoomTryDto message = tryMessage(TRY_MESSAGE);
    GameRoomResultsDto checkResult = decidedCheckResult();
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);
    when(hangmanGameServiceClient.validateTry(anyString(), any(GameRoomDto.class)))
        .thenReturn(checkResult);

    GameRoomResultsDto resultsDto = multiplayerHangmanService.processTry(ROOM_ID, message);

    assertThat(resultsDto).isSameAs(checkResult);

    ArgumentCaptor<GameRoomDto> gameRoomCaptor = ArgumentCaptor.forClass(GameRoomDto.class);
    verify(hangmanGameServiceClient).validateTry(anyString(), gameRoomCaptor.capture());
    GameRoomDto postedGameRoom = gameRoomCaptor.getValue();
    assertThat(postedGameRoom.getGameRoomInfoDto()).isSameAs(room);
    assertThat(postedGameRoom.getGameRoomTryDto()).isSameAs(message);
  }

  @Test
  void testProcessTryWrapsRoomLookupFailuresInAServiceException() {

    RestClientException roomLookupFailure = new RestClientException(FAILURE_MESSAGE);
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenThrow(roomLookupFailure);

    assertThatThrownBy(() -> multiplayerHangmanService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(HangmanServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testProcessTryWrapsCheckFailuresInAServiceException() {

    GameRoomInfoDto room = roomInfo();
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);
    RestClientException checkFailure = new RestClientException(FAILURE_MESSAGE);
    when(hangmanGameServiceClient.validateTry(anyString(), any(GameRoomDto.class)))
        .thenThrow(checkFailure);

    assertThatThrownBy(() -> multiplayerHangmanService.processTry(ROOM_ID, tryMessage(TRY_MESSAGE)))
        .isInstanceOf(HangmanServiceException.class)
        .hasMessage(FAILURE_MESSAGE);
  }

  @Test
  void testJoinSeatsTheSenderThroughTheGameServiceAndBroadcastsThePersistedRoom() {

    GameRoomInfoDto joined = roomInfoWithUsers("user-1", null, false, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(hangmanGameServiceClient.joinRoom(ROOM_ID, new PlayerCommand("user-1")))
        .thenReturn(joined);

    LobbyDto assignedMessage =
        multiplayerHangmanService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_JOIN);
    assertThat(assignedMessage.getSecondUserUsername()).isNull();
    verify(hangmanGameServiceClient).joinRoom(ROOM_ID, new PlayerCommand("user-1"));
  }

  @Test
  void testReadyPersistsReadinessAndBroadcastsTheReReadRoom() {

    GameRoomInfoDto ready = roomInfoWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(ready);

    LobbyDto assignedMessage =
        multiplayerHangmanService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_READY, null, null, null, null));

    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    assertThat(assignedMessage.getSecondUserStatus()).isEqualTo(STATUS_JOIN);
    verify(hangmanGameServiceClient).markReady(ROOM_ID, new PlayerCommand("user-1"));
  }

  @Test
  void testUnknownStatusReReadsTheRoomWithoutMutatingIt() {

    GameRoomInfoDto room = roomInfoWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerHangmanService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, UNKNOWN_STATUS, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    verify(hangmanGameServiceClient, never()).joinRoom(anyString(), any(PlayerCommand.class));
    verify(hangmanGameServiceClient, never()).markReady(anyString(), any(PlayerCommand.class));
  }

  @Test
  void testJoinWithoutAUsernameReReadsTheRoom() {

    GameRoomInfoDto room = roomInfoWithUsers("user-1", null, false, false);
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerHangmanService.assignLobbySlot(
            ROOM_ID, lobbyMessage(null, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    verify(hangmanGameServiceClient, never()).joinRoom(anyString(), any(PlayerCommand.class));
  }

  @Test
  void testJoinFailureBroadcastsThePersistedRoomInsteadOfErroring() {

    GameRoomInfoDto room = roomInfoWithUsers("user-1", "user-2", true, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    when(hangmanGameServiceClient.joinRoom(ROOM_ID, new PlayerCommand("user-1")))
        .thenThrow(new RestClientException(FAILURE_MESSAGE));
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerHangmanService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_JOIN, null, null, null, null));

    assertThat(assignedMessage.getFirstUserUsername()).isEqualTo(SENDER_USERNAME);
    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_READY);
    assertThat(assignedMessage.getSecondUserUsername()).isEqualTo(OTHER_USERNAME);
    verify(hangmanGameServiceClient).findRoom(ROOM_ID);
  }

  @Test
  void testReadyFailureBroadcastsThePersistedRoomInsteadOfErroring() {

    GameRoomInfoDto room = roomInfoWithUsers("user-1", "user-2", false, false);
    when(userServiceClient.findByUsername(SENDER_USERNAME))
        .thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-1")).thenReturn(new User("user-1", SENDER_USERNAME));
    when(userServiceClient.findById("user-2")).thenReturn(new User("user-2", OTHER_USERNAME));
    org.mockito.Mockito.doThrow(new RestClientException(FAILURE_MESSAGE))
        .when(hangmanGameServiceClient)
        .markReady(ROOM_ID, new PlayerCommand("user-1"));
    when(hangmanGameServiceClient.findRoom(ROOM_ID)).thenReturn(room);

    LobbyDto assignedMessage =
        multiplayerHangmanService.assignLobbySlot(
            ROOM_ID, lobbyMessage(SENDER_USERNAME, STATUS_READY, null, null, null, null));

    assertThat(assignedMessage.getFirstUserStatus()).isEqualTo(STATUS_JOIN);
    assertThat(assignedMessage.getSecondUserStatus()).isEqualTo(STATUS_JOIN);
    verify(hangmanGameServiceClient).findRoom(ROOM_ID);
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

  private static GameRoomInfoDto roomInfoWithUsers(
      String firstUserId, String secondUserId, boolean firstReady, boolean secondReady) {

    GameRoomInfoDto room = new GameRoomInfoDto();
    room.setGameRoomId(ROOM_ID);
    if (firstUserId != null) {
      RoomUserDto first = new RoomUserDto();
      first.setUserId(firstUserId);
      room.setFirstUser(first);
    }
    if (secondUserId != null) {
      RoomUserDto second = new RoomUserDto();
      second.setUserId(secondUserId);
      room.setSecondUser(second);
    }
    room.setFirstUserReady(firstReady);
    room.setSecondUserReady(secondReady);
    return room;
  }

  private static GameRoomInfoDto roomInfo() {

    GameRoomInfoDto room = new GameRoomInfoDto();
    room.setGameRoomId(ROOM_ID);
    return room;
  }

  private static GameRoomTryDto tryMessage(String message) {

    GameRoomTryDto messageDto = new GameRoomTryDto();
    messageDto.setMessage(message);
    return messageDto;
  }

  private static GameRoomResultsDto decidedCheckResult() {

    GameRoomResultsDto resultsDto = new GameRoomResultsDto();
    resultsDto.setWinnerId(WINNER_ID);
    resultsDto.setLoserId(LOSER_ID);
    resultsDto.setDraw(true);
    return resultsDto;
  }
}
