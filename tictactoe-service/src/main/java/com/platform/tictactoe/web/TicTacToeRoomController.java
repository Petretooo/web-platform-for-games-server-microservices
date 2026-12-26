package com.platform.tictactoe.web;

import com.platform.common.api.PageSlice;
import com.platform.tictactoe.dto.AddPlayerCommand;
import com.platform.tictactoe.dto.CloseRoomCommand;
import com.platform.tictactoe.dto.GameRoomTicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeDto;
import com.platform.tictactoe.dto.TicTacToeGameResponse;
import com.platform.tictactoe.dto.TicTacToePlayerDto;
import com.platform.tictactoe.dto.TicTacToeResultDto;
import com.platform.tictactoe.dto.TicTacToeTryDto;
import com.platform.tictactoe.kafka.GameRecordProducerService;
import com.platform.tictactoe.model.TicTacToeGameRoom;
import com.platform.tictactoe.service.gameroom.TicTacToeGameRoomService;
import com.platform.tictactoe.service.multiplayer.TicTacToeMultiplayerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface of the tic-tac-toe multiplayer game, {@code /api/v1/tictactoe/rooms}: rooms
 * are listed, created, joined, left, closed and their moves validated. The handlers stay thin —
 * the room and the multiplayer services perform all the game logic.
 */
@Validated
@RestController
@RequestMapping(TicTacToeRoomController.ROOMS_BASE_PATH)
@Tag(name = "Tic-Tac-Toe Rooms", description = "Tic-tac-toe multiplayer rooms")
public class TicTacToeRoomController {

  /** Name of the room-id path variable used by every room endpoint. */
  private static final String ROOM_ID_PATH_VARIABLE = "roomId";

  /**
   * The base path every tic-tac-toe multiplayer endpoint lives under.
   */
  static final String ROOMS_BASE_PATH = "/api/v1/tictactoe/rooms";

  /**
   * The endpoint recorded when a game room is created. Wire contract: must not change — the
   * stats record keeps this exact endpoint string.
   */
  static final String CREATE_GAME_ROOM_ENDPOINT = ROOMS_BASE_PATH + "/create";

  /**
   * The service managing the tic-tac-toe game rooms.
   */
  private final TicTacToeGameRoomService gameRoomService;

  /**
   * The service checking the played moves.
   */
  private final TicTacToeMultiplayerService multiplayerService;

  /**
   * The producer publishing the game-stats records.
   */
  private final GameRecordProducerService gameRecordProducerService;

  /**
   * Constructs the controller over the room service, the multiplayer service and the record
   * producer.
   *
   * @param gameRoomService the service managing the tic-tac-toe game rooms
   * @param multiplayerService the service checking the played moves
   * @param gameRecordProducerService the producer publishing the game-stats records
   */
  public TicTacToeRoomController(
      TicTacToeGameRoomService gameRoomService,
      TicTacToeMultiplayerService multiplayerService,
      GameRecordProducerService gameRecordProducerService) {

    this.gameRoomService = gameRoomService;
    this.multiplayerService = multiplayerService;
    this.gameRecordProducerService = gameRecordProducerService;
  }

  /**
   * Returns one bounded page of active game rooms.
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the rooms of the requested page
   */
  @Operation(summary = "Returns one bounded page of active game rooms")
  @GetMapping
  public ResponseEntity<List<TicTacToeGameResponse.TicTacToeGameRoomResponse>> listRooms(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<TicTacToeGameResponse.TicTacToeGameRoomResponse> rooms =
        PageSlice.slice(
            gameRoomService.getAllRooms().stream().map(TicTacToeGameResponse::fromRoom).toList(),
            page,
            size);
    return ResponseEntity.ok(rooms);
  }

  /**
   * Returns one game room by its id.
   *
   * @param roomId the id of the room to load
   * @return the room with the given id
   */
  @Operation(summary = "Returns one game room by its id")
  @GetMapping(value = "/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> getRoom(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId) {

    return ResponseEntity.ok(TicTacToeGameResponse.fromRoom(gameRoomService.getRoom(roomId)));
  }

  /**
   * Creates a new tic-tac-toe game room and records the creation. A null body creates no room,
   * publishes no record, and returns 400 (EVT-01: one SUCCESS record per actual creation).
   *
   * @param dto the room creation payload
   * @return the 201 response carrying the created room
   */
  @Operation(
      summary =
          "Creates a new tic-tac-toe game room and records the creation. A null body creates no room,")
  @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> createRoom(
      @Valid @RequestBody GameRoomTicTacToeDto dto) {

    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    TicTacToeGameRoom room = gameRoomService.createRoom(dto.getGameRoomName());

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ROOM_ENDPOINT, room.getGameRoomId());

    return ResponseEntity.created(URI.create(ROOMS_BASE_PATH + "/" + room.getGameRoomId()))
        .body(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Deletes one game room by its id.
   *
   * @param roomId the id of the room to delete
   * @return the 204 response
   */
  @Operation(summary = "Deletes one game room by its id")
  @DeleteMapping(value = "/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteRoom(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId) {

    gameRoomService.deleteRoom(roomId);
    return ResponseEntity.noContent().build();
  }

  /**
   * Returns the game of one room by the room's id.
   *
   * @param roomId the id of the room whose game to load
   * @return the game of the given room
   */
  @Operation(summary = "Returns the game of one room by the room's id")
  @GetMapping(value = "/{roomId}/game", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse> getRoomGame(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId) {

    TicTacToeGameRoom room = gameRoomService.getRoom(roomId);
    return ResponseEntity.ok(TicTacToeGameResponse.from(room.getGame()));
  }

  /**
   * Adds the player of the command to the given room and returns the updated room.
   *
   * @param roomId the id of the room to join
   * @param command the player joining the room
   * @return the updated room
   */
  @Operation(
      summary = "Adds the player of the command to the given room and returns the updated room")
  @PostMapping(value = "/{roomId}/players", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> addPlayer(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody AddPlayerCommand command) {

    TicTacToePlayerDto roomPlayerDto = new TicTacToePlayerDto();
    roomPlayerDto.setGameRoomId(roomId);
    roomPlayerDto.setUserId(command.userId());
    gameRoomService.joinRoom(roomPlayerDto);

    TicTacToeGameRoom room = gameRoomService.getRoom(roomId);
    return ResponseEntity.ok(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Removes the player with the given id from the given room and returns the updated room.
   *
   * @param roomId the id of the room to leave
   * @param userId the id of the player leaving the room
   * @return the updated room
   */
  @Operation(
      summary =
          "Removes the player with the given id from the given room and returns the updated room")
  @DeleteMapping(value = "/{roomId}/players/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> removePlayer(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @PathVariable("userId") @NotBlank @Size(max = 100) String userId) {

    TicTacToePlayerDto roomPlayerDto = new TicTacToePlayerDto();
    roomPlayerDto.setGameRoomId(roomId);
    roomPlayerDto.setUserId(userId);
    gameRoomService.leaveRoom(roomPlayerDto);

    TicTacToeGameRoom room = gameRoomService.getRoom(roomId);
    return ResponseEntity.ok(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Marks the player of the command ready in the given room (GAME-13): readiness is persisted
   * server-side and the room transitions to READY when both players are ready.
   *
   * @param roomId the id of the room
   * @param command the player marking themselves ready
   * @return the updated room
   */
  @Operation(summary = "Marks the player of the command ready in the given room")
  @PostMapping(value = "/{roomId}/ready", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> markReady(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody AddPlayerCommand command) {

    gameRoomService.markReady(roomId, command.userId());

    TicTacToeGameRoom room = gameRoomService.getRoom(roomId);
    return ResponseEntity.ok(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Closes the given room and records the winner's username on its game.
   *
   * @param roomId the id of the room to close
   * @param command the winner whose username is recorded
   * @return the 204 response
   */
  @Operation(summary = "Closes the given room and records the winner's username on its game")
  @PostMapping(value = "/{roomId}/close", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> closeRoom(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody CloseRoomCommand command) {

    gameRoomService.closeRoom(roomId, command.winnerUsername());
    return ResponseEntity.noContent().build();
  }

  /**
   * Checks one played move against the server-side truth and returns the authoritative result.
   *
   * @param roomId the id of the room the move was played in
   * @param tryDto the room the move was played in and the move itself
   * @return the result of the checked move
   */
  @Operation(
      summary =
          "Checks one played move against the server-side truth and returns the authoritative result")
  @PostMapping(value = "/{roomId}/validations", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeResultDto> validateMove(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody TicTacToeTryDto tryDto) {

    TicTacToeGameRoom room = tryDto.getRoom();
    TicTacToeDto message = tryDto.getMessage();

    TicTacToeResultDto result = multiplayerService.validateTry(room, message);
    return ResponseEntity.ok(result);
  }
}
