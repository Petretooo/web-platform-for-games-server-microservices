package dotsandboxes.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dotsandboxes.dto.DotsAndBoxesDto;
import dotsandboxes.dto.DotsAndBoxesPlayerDto;
import dotsandboxes.dto.DotsAndBoxesResultDto;
import dotsandboxes.dto.DotsAndBoxesTryDto;
import dotsandboxes.dto.GameDetailsDto;
import dotsandboxes.dto.GameResponse;
import dotsandboxes.dto.GameRoomDotsAndBoxesDto;
import dotsandboxes.kafka.GameRecordProducerService;
import dotsandboxes.model.GameRoom;
import dotsandboxes.service.gameroom.GameRoomService;
import dotsandboxes.service.multiplayer.DotsAndBoxesMultiplayerService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link MultiplayerApi}: every handler delegates to the room, the multiplayer
 * service or the record producer and hands the result straight back; the creation handler publishes
 * its stats record even for an empty body.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerApiTest {

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "room-name";

  private static final String USERNAME = "Peter";

  @Mock private GameRoomService gameRoomService;

  @Mock private DotsAndBoxesMultiplayerService multiplayerService;

  @Mock private GameRecordProducerService gameRecordProducerService;

  @InjectMocks private MultiplayerApi controller;

  @Test
  void testGetAllGameRoomDelegatesToTheService() {

    List<GameRoom> rooms = List.of(new GameRoom());
    when(gameRoomService.getAllRooms()).thenReturn(rooms);

    ResponseEntity<List<GameResponse.GameRoomResponse>> response = controller.getAllGameRoom(1, 20);

    verify(gameRoomService).getAllRooms();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(1);
  }

  @Test
  void testGetGameRoomDelegatesToTheService() {

    GameRoom room = new GameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(room);

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.getGameRoom(ROOM_ID);

    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomCreatesTheRoomAndPublishesTheRecord() {

    GameRoomDotsAndBoxesDto dto = new GameRoomDotsAndBoxesDto();
    dto.setGameRoomName(ROOM_NAME);
    GameRoom createdRoom = new GameRoom();
    when(gameRoomService.createTicTacToeGameRoom(ROOM_NAME)).thenReturn(createdRoom);

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.createGameRoom(dto);

    verify(gameRoomService).createTicTacToeGameRoom(ROOM_NAME);
    verify(gameRecordProducerService).sendGameRecord(MultiplayerApi.CREATE_GAME_ROOM_ENDPOINT);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomWithEmptyBodyPublishesNothing() {

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.createGameRoom(null);

    verifyNoInteractions(gameRoomService, gameRecordProducerService);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNull();
  }

  @Test
  void testDeleteGameRoomDelegatesToTheService() {

    controller.deleteGameRoom(ROOM_ID);

    verify(gameRoomService).deleteGameRoom(ROOM_ID);
  }

  @Test
  void testGetGameByRoomReturnsTheBoardStateOfTheRoom() {

    GameRoom room = new GameRoom();
    GameDetailsDto gameDetails = new GameDetailsDto();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(room);
    when(gameRoomService.getGameDetails(room)).thenReturn(gameDetails);

    ResponseEntity<GameDetailsDto> response = controller.getGameByRoom(ROOM_ID);

    verify(gameRoomService).getGameRoom(ROOM_ID);
    verify(gameRoomService).getGameDetails(room);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(gameDetails);
  }

  @Test
  void testJoinGameRoomJoinsAndReturnsTheUpdatedRoom() {

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(ROOM_ID);
    GameRoom updatedRoom = new GameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.joinGameRoom(roomPlayerDto);

    verify(gameRoomService).joinGameRoom(roomPlayerDto);
    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testLeaveGameRoomLeavesAndReturnsTheUpdatedRoom() {

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(ROOM_ID);
    GameRoom updatedRoom = new GameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<GameResponse.GameRoomResponse> response =
        controller.leaveGameRoom(roomPlayerDto);

    verify(gameRoomService).leaveGameRoom(roomPlayerDto);
    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testUpdateGameRoomDelegatesToTheService() {

    controller.updateGameRoom(ROOM_ID, USERNAME);

    verify(gameRoomService).updateGameRoom(ROOM_ID, USERNAME);
  }

  @Test
  void testCheckGameDelegatesToTheMultiplayerService() {

    GameRoom room = new GameRoom();
    DotsAndBoxesDto message = new DotsAndBoxesDto();
    DotsAndBoxesTryDto tryDto = new DotsAndBoxesTryDto();
    tryDto.setRoom(room);
    tryDto.setMessage(message);
    DotsAndBoxesResultDto serviceResult = new DotsAndBoxesResultDto();
    when(multiplayerService.checkGame(room, message)).thenReturn(serviceResult);

    ResponseEntity<DotsAndBoxesResultDto> response = controller.checkGame(tryDto);

    verify(multiplayerService).checkGame(room, message);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(serviceResult);
  }
}
