package com.platform.dotsandboxes.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.dto.AddPlayerCommand;
import com.platform.dotsandboxes.dto.CloseRoomCommand;
import com.platform.dotsandboxes.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesTryDto;
import com.platform.dotsandboxes.dto.GameDetailsDto;
import com.platform.dotsandboxes.dto.GameResponse;
import com.platform.dotsandboxes.dto.GameRoomDotsAndBoxesDto;
import com.platform.dotsandboxes.kafka.GameRecordProducerService;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.service.gameroom.GameRoomService;
import com.platform.dotsandboxes.service.multiplayer.DotsAndBoxesMultiplayerService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link DotsAndBoxesRoomController}: every handler delegates to the room, the
 * multiplayer service or the record producer and hands the result straight back.
 */
@ExtendWith(MockitoExtension.class)
class DotsAndBoxesRoomControllerTest {

  private static final String ROOM_ID = "room-1";

  private static final String ROOM_NAME = "room-name";

  private static final String USERNAME = "Peter";

  @Mock private GameRoomService gameRoomService;

  @Mock private DotsAndBoxesMultiplayerService multiplayerService;

  @Mock private GameRecordProducerService gameRecordProducerService;

  @InjectMocks private DotsAndBoxesRoomController controller;

  @Test
  void testGetAllGameRoomDelegatesToTheService() {

    List<GameRoom> rooms = List.of(new GameRoom());
    when(gameRoomService.getAllRooms()).thenReturn(rooms);

    ResponseEntity<List<GameResponse.GameRoomResponse>> response = controller.listRooms(1, 20);

    verify(gameRoomService).getAllRooms();
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).hasSize(1);
  }

  @Test
  void testGetGameRoomDelegatesToTheService() {

    GameRoom room = new GameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(room);

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.getRoom(ROOM_ID);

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

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.createRoom(dto);

    verify(gameRoomService).createTicTacToeGameRoom(ROOM_NAME);
    verify(gameRecordProducerService)
        .sendGameRecord(DotsAndBoxesRoomController.CREATE_GAME_ROOM_ENDPOINT);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCreateGameRoomWithEmptyBodyPublishesNothing() {

    ResponseEntity<GameResponse.GameRoomResponse> response = controller.createRoom(null);

    verifyNoInteractions(gameRoomService, gameRecordProducerService);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNull();
  }

  @Test
  void testDeleteRoomDelegatesToTheService() {

    ResponseEntity<Void> response = controller.deleteRoom(ROOM_ID);

    verify(gameRoomService).deleteGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
  }

  @Test
  void testGetGameByRoomReturnsTheBoardStateOfTheRoom() {

    GameRoom room = new GameRoom();
    GameDetailsDto gameDetails = new GameDetailsDto();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(room);
    when(gameRoomService.getGameDetails(room)).thenReturn(gameDetails);

    ResponseEntity<GameDetailsDto> response = controller.getRoomGame(ROOM_ID);

    verify(gameRoomService).getGameRoom(ROOM_ID);
    verify(gameRoomService).getGameDetails(room);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(gameDetails);
  }

  @Test
  void testAddPlayerJoinsAndReturnsTheUpdatedRoom() {

    GameRoom updatedRoom = new GameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<GameResponse.GameRoomResponse> response =
        controller.addPlayer(ROOM_ID, new AddPlayerCommand("user-1"));

    verify(gameRoomService)
        .joinGameRoom(
            argThat(
                dto -> ROOM_ID.equals(dto.getGameRoomId()) && "user-1".equals(dto.getUserId())));
    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testRemovePlayerLeavesAndReturnsTheUpdatedRoom() {

    GameRoom updatedRoom = new GameRoom();
    when(gameRoomService.getGameRoom(ROOM_ID)).thenReturn(updatedRoom);

    ResponseEntity<GameResponse.GameRoomResponse> response =
        controller.removePlayer(ROOM_ID, "user-1");

    verify(gameRoomService)
        .leaveGameRoom(
            argThat(
                dto -> ROOM_ID.equals(dto.getGameRoomId()) && "user-1".equals(dto.getUserId())));
    verify(gameRoomService).getGameRoom(ROOM_ID);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
  }

  @Test
  void testCloseRoomDelegatesToTheService() {

    ResponseEntity<Void> response = controller.closeRoom(ROOM_ID, new CloseRoomCommand(USERNAME));

    verify(gameRoomService).updateGameRoom(ROOM_ID, USERNAME);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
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

    ResponseEntity<DotsAndBoxesResultDto> response = controller.validateMove(ROOM_ID, tryDto);

    verify(multiplayerService).checkGame(room, message);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isSameAs(serviceResult);
  }
}
