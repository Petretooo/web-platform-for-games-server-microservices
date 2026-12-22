package tictactoe.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tictactoe.dto.GameRoomTicTacToeDto;
import tictactoe.dto.TicTacToeDto;
import tictactoe.dto.TicTacToeGameResponse;
import tictactoe.dto.TicTacToePlayerDto;
import tictactoe.dto.TicTacToeResultDto;
import tictactoe.dto.TicTacToeTryDto;
import tictactoe.kafka.GameRecordProducerService;
import tictactoe.model.TicTacToeGame;
import tictactoe.model.TicTacToeGameRoom;
import tictactoe.service.gameroom.TicTacToeGameRoomService;
import tictactoe.service.multiplayer.TicTacToeMultiplayerService;

/**
 * Unit tests for {@link MultiplayerTicTacToeApi}: every handler delegates to the room, the
 * multiplayer service or the record producer and hands the result straight back; the creation
 * handler publishes its stats record even for an empty body.
 */
@ExtendWith(MockitoExtension.class)
class MultiplayerTicTacToeApiTest {

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "room-name";

  private static final String USERNAME = "Peter";

  @Mock private TicTacToeGameRoomService gameRoomService;

  @Mock private TicTacToeMultiplayerService multiplayerService;

  @Mock private GameRecordProducerService gameRecordProducerService;

  @InjectMocks private MultiplayerTicTacToeApi controller;

  @Test
  void testGetAllGameRoomDelegatesToTheService() {

    List<TicTacToeGameRoom> rooms = List.of(new TicTacToeGameRoom());
    when(gameRoomService.getAllRooms()).thenReturn(rooms);

    ResponseEntity<List<TicTacToeGameResponse.TicTacToeGameRoomResponse>> response =
        controller.getAllGameRoom(1, 20);

    verify(gameRoomService).getAllRooms();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(1);
  }

  @Test
  void testGetGameRoomDelegatesToTheService() {

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(room);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.getGameRoom(ROOM_ID);

    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomCreatesTheRoomAndPublishesTheRecord() {

    GameRoomTicTacToeDto dto = new GameRoomTicTacToeDto();
    dto.setGameRoomName(ROOM_NAME);
    TicTacToeGameRoom createdRoom = new TicTacToeGameRoom();
    when(gameRoomService.createTicTacToeGameRoom(ROOM_NAME)).thenReturn(createdRoom);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.createGameRoomTicTacToe(dto);

    verify(gameRoomService).createTicTacToeGameRoom(ROOM_NAME);
    verify(gameRecordProducerService)
        .sendGameRecord(MultiplayerTicTacToeApi.CREATE_GAME_ROOM_ENDPOINT);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomWithEmptyBodyPublishesNothing() {

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.createGameRoomTicTacToe(null);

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
  void testGetGameByRoomReturnsTheGameOfTheRoom() {

    TicTacToeGame game = new TicTacToeGame();
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGame(game);
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(room);

    ResponseEntity<TicTacToeGameResponse> response = controller.getGameByRoom(ROOM_ID);

    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testJoinGameRoomJoinsAndReturnsTheUpdatedRoom() {

    TicTacToePlayerDto roomPlayerDto = new TicTacToePlayerDto();
    roomPlayerDto.setGameRoomId(ROOM_ID);
    TicTacToeGameRoom updatedRoom = new TicTacToeGameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.joinGameRoom(roomPlayerDto);

    verify(gameRoomService).joinGameRoom(roomPlayerDto);
    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testLeaveGameRoomLeavesAndReturnsTheUpdatedRoom() {

    TicTacToePlayerDto roomPlayerDto = new TicTacToePlayerDto();
    roomPlayerDto.setGameRoomId(ROOM_ID);
    TicTacToeGameRoom updatedRoom = new TicTacToeGameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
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

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    TicTacToeDto message = new TicTacToeDto();
    TicTacToeTryDto tryDto = new TicTacToeTryDto();
    tryDto.setRoom(room);
    tryDto.setMessage(message);
    TicTacToeResultDto serviceResult = new TicTacToeResultDto();
    when(multiplayerService.checkGame(room, message)).thenReturn(serviceResult);

    ResponseEntity<TicTacToeResultDto> response = controller.checkGame(tryDto);

    verify(multiplayerService).checkGame(room, message);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(serviceResult);
  }
}
