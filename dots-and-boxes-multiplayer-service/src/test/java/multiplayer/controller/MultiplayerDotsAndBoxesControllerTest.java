package multiplayer.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import multiplayer.dto.DotsAndBoxesDto;
import multiplayer.dto.DotsAndBoxesResultDto;
import multiplayer.dto.LobbyDto;
import multiplayer.service.MultiplayerDotsAndBoxesService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link MultiplayerDotsAndBoxesController}: both STOMP handlers delegate to the
 * multiplayer service and hand its result straight back for broadcasting.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerDotsAndBoxesControllerTest {

  private static final String ROOM_ID = "room-1";

  @Mock private MultiplayerDotsAndBoxesService multiplayerDotsAndBoxesService;

  @InjectMocks private MultiplayerDotsAndBoxesController controller;

  @Test
  void testReceiveTryDelegatesToTheServiceAndReturnsTheResult() {

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    DotsAndBoxesResultDto serviceResult = new DotsAndBoxesResultDto();
    when(multiplayerDotsAndBoxesService.processGameTry(ROOM_ID, message)).thenReturn(serviceResult);

    DotsAndBoxesResultDto resultsDto = controller.receiveTry(ROOM_ID, message);

    verify(multiplayerDotsAndBoxesService).processGameTry(ROOM_ID, message);
    assertThat(resultsDto).isSameAs(serviceResult);
  }

  @Test
  void testLobbyDelegatesToTheServiceAndReturnsTheAssignedMessage() {

    LobbyDto message = new LobbyDto();
    LobbyDto assignedMessage = new LobbyDto();
    when(multiplayerDotsAndBoxesService.assignLobbySlot(message)).thenReturn(assignedMessage);

    LobbyDto returnedMessage = controller.lobby(ROOM_ID, message);

    verify(multiplayerDotsAndBoxesService).assignLobbySlot(message);
    assertThat(returnedMessage).isSameAs(assignedMessage);
  }
}
