package multiplayer.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import multiplayer.dto.GameRoomResultsDto;
import multiplayer.dto.GameRoomTryDto;
import multiplayer.dto.LobbyDto;
import multiplayer.service.MultiplayerHangmanService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link MultiplayerHangmanController}: both STOMP handlers delegate to the
 * multiplayer service and hand its result straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerHangmanControllerTest {

  private static final String ROOM_ID = "room-1";

  @Mock private MultiplayerHangmanService multiplayerHangmanService;

  @InjectMocks private MultiplayerHangmanController controller;

  @Test
  void testReceiveHangmanTryDelegatesToTheServiceAndReturnsTheResult() {

    GameRoomTryDto message = new GameRoomTryDto();
    GameRoomResultsDto serviceResult = new GameRoomResultsDto();
    when(multiplayerHangmanService.processTry(ROOM_ID, message)).thenReturn(serviceResult);

    GameRoomResultsDto resultsDto = controller.receiveHangmanTry(ROOM_ID, message);

    verify(multiplayerHangmanService).processTry(ROOM_ID, message);
    assertThat(resultsDto).isSameAs(serviceResult);
  }

  @Test
  void testLobbyDelegatesToTheServiceAndReturnsTheAssignedMessage() {

    LobbyDto message = new LobbyDto();
    LobbyDto assignedMessage = new LobbyDto();
    when(multiplayerHangmanService.assignLobbySlot(message)).thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message);

    verify(multiplayerHangmanService).assignLobbySlot(message);
    assertThat(returnedMessage).isSameAs(assignedMessage);
  }
}
