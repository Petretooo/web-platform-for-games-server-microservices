package com.platform.tictactoe.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.tictactoe.dto.AddPlayerCommand;
import com.platform.tictactoe.dto.CloseRoomCommand;
import com.platform.tictactoe.dto.GameRoomTicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeGameResponse;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.dto.TicTacToeTryDto;
import com.platform.tictactoe.kafka.GameRecordProducerService;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.service.gameroom.TicTacToeGameRoomService;
import com.platform.tictactoe.service.multiplayer.TicTacToeMultiplayerService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link TicTacToeRoomController}: every handler delegates to the room, the
 * multiplayer service or the record producer and hands the result straight back.
 */
@ExtendWith(MockitoExtension.class)
class TicTacToeRoomControllerTest {

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "room-name";

  private static final String USERNAME = "Peter";

  @Mock private TicTacToeGameRoomService gameRoomService;

  @Mock private TicTacToeMultiplayerService multiplayerService;

  @Mock private GameRecordProducerService gameRecordProducerService;

  @InjectMocks private TicTacToeRoomController controller;

  @Test
  void testGetAllGameRoomDelegatesToTheService() {

    List<TicTacToeGameRoom> rooms = List.of(new TicTacToeGameRoom());
    when(gameRoomService.getAllRooms()).thenReturn(rooms);

    ResponseEntity<List<TicTacToeGameResponse.TicTacToeGameRoomResponse>> response =
        controller.listRooms(1, 20);

    verify(gameRoomService).getAllRooms();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(1);
  }

  @Test
  void testGetGameRoomDelegatesToTheService() {

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    when(gameRoomService.getRoom(ROOM_ID)).thenReturn(room);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.getRoom(ROOM_ID);

    verify(gameRoomService).getRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomCreatesTheRoomAndPublishesTheRecord() {

    GameRoomTicTacToeDto dto = new GameRoomTicTacToeDto();
    dto.setGameRoomName(ROOM_NAME);
    TicTacToeGameRoom createdRoom = new TicTacToeGameRoom();
    createdRoom.setGameRoomId(ROOM_ID);
    when(gameRoomService.createRoom(ROOM_NAME)).thenReturn(createdRoom);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.createRoom(dto);

    verify(gameRoomService).createRoom(ROOM_NAME);
    verify(gameRecordProducerService)
        .sendGameRecord(TicTacToeRoomController.CREATE_GAME_ROOM_ENDPOINT, ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomWithEmptyBodyPublishesNothing() {

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.createRoom(null);

    verifyNoInteractions(gameRoomService, gameRecordProducerService);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNull();
  }

  @Test
  void testDeleteRoomDelegatesToTheService() {

    ResponseEntity<Void> response = controller.deleteRoom(ROOM_ID);

    verify(gameRoomService).deleteRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
  }

  @Test
  void testGetGameByRoomReturnsTheGameOfTheRoom() {

    TicTacToeGame game = new TicTacToeGame();
    game.setVersion(7L);
    TicTacToeGameRoom room = new TicTacToeGameRoom();
    room.setGame(game);
    when(gameRoomService.getRoom(ROOM_ID)).thenReturn(room);

    ResponseEntity<TicTacToeGameResponse> response = controller.getRoomGame(ROOM_ID);

    verify(gameRoomService).getRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
    // RT-03: the snapshot carries the authoritative version for resync guards.
    assertThat(response.getBody().gameVersion()).isEqualTo(7L);
  }

  @Test
  void testAddPlayerJoinsAndReturnsTheUpdatedRoom() {

    TicTacToeGameRoom updatedRoom = new TicTacToeGameRoom();
    when(gameRoomService.getRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.addPlayer(ROOM_ID, new AddPlayerCommand("user-1"));

    verify(gameRoomService)
        .joinRoom(
            argThat(
                dto -> ROOM_ID.equals(dto.getGameRoomId()) && "user-1".equals(dto.getUserId())));
    verify(gameRoomService).getRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testRemovePlayerLeavesAndReturnsTheUpdatedRoom() {

    TicTacToeGameRoom updatedRoom = new TicTacToeGameRoom();
    when(gameRoomService.getRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> response =
        controller.removePlayer(ROOM_ID, "user-1");

    verify(gameRoomService)
        .leaveRoom(
            argThat(
                dto -> ROOM_ID.equals(dto.getGameRoomId()) && "user-1".equals(dto.getUserId())));
    verify(gameRoomService).getRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCloseRoomDelegatesToTheService() {

    ResponseEntity<Void> response = controller.closeRoom(ROOM_ID, new CloseRoomCommand(USERNAME));

    verify(gameRoomService).closeRoom(ROOM_ID, USERNAME);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
  }

  @Test
  void testCheckGameDelegatesToTheMultiplayerService() {

    TicTacToeGameRoom room = new TicTacToeGameRoom();
    TicTacToeDto message = new TicTacToeDto();
    TicTacToeTryDto tryDto = new TicTacToeTryDto();
    tryDto.setRoom(room);
    tryDto.setMessage(message);
    TicTacToeResultDto serviceResult = new TicTacToeResultDto();
    when(multiplayerService.validateTry(room, message)).thenReturn(serviceResult);

    ResponseEntity<TicTacToeResultDto> response = controller.validateMove(ROOM_ID, tryDto);

    verify(multiplayerService).validateTry(room, message);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(serviceResult);
  }
}
