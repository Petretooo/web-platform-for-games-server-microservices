package multiplayer.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import multiplayer.dto.LobbyDto;
import multiplayer.dto.TicTacToeDto;
import multiplayer.dto.TicTacToeResultDto;
import multiplayer.service.MultiplayerTicTacToeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link MultiplayerTicTacToeController}: both STOMP handlers delegate to the
 * multiplayer service and hand its result straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerTicTacToeControllerTest {

  private static final String ROOM_ID = "room-1";

  @Mock private MultiplayerTicTacToeService multiplayerTicTacToeService;

  @InjectMocks private MultiplayerTicTacToeController controller;

  @Test
  void testReceiveTryDelegatesToTheServiceAndReturnsTheResult() {

    TicTacToeDto message = new TicTacToeDto();
    TicTacToeResultDto serviceResult = new TicTacToeResultDto();
    when(multiplayerTicTacToeService.processGameTry(ROOM_ID, message)).thenReturn(serviceResult);

    TicTacToeResultDto resultsDto = controller.receiveTry(ROOM_ID, message);

    verify(multiplayerTicTacToeService).processGameTry(ROOM_ID, message);
    assertThat(resultsDto).isSameAs(serviceResult);
  }

  @Test
  void testLobbyDelegatesToTheServiceAndReturnsTheAssignedMessage() {

    LobbyDto message = new LobbyDto();
    LobbyDto assignedMessage = new LobbyDto();
    when(multiplayerTicTacToeService.assignLobbySlot(message)).thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message);

    verify(multiplayerTicTacToeService).assignLobbySlot(message);
    assertThat(returnedMessage).isSameAs(assignedMessage);
  }
}
