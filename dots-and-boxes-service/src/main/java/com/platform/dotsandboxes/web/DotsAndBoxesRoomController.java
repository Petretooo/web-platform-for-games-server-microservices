package com.platform.dotsandboxes.web;

import com.platform.common.api.PageSlice;
import com.platform.dotsandboxes.dto.AddPlayerCommand;
import com.platform.dotsandboxes.dto.CloseRoomCommand;
import com.platform.dotsandboxes.dto.DotsAndBoxesPlayerDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesTryDto;
import com.platform.dotsandboxes.dto.GameDetailsDto;
import com.platform.dotsandboxes.dto.GameResponse;
import com.platform.dotsandboxes.dto.GameRoomDotsAndBoxesDto;
import com.platform.dotsandboxes.kafka.GameRecordProducerService;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.service.gameroom.GameRoomService;
import com.platform.dotsandboxes.service.multiplayer.DotsAndBoxesMultiplayerService;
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
 * The REST surface over the dots-and-boxes rooms, {@code /api/v1/dots-and-boxes/rooms}: rooms are
 * listed, read, created, joined, left, closed and their boards are read. The handlers stay thin —
 * the room and the multiplayer services perform all the game logic.
 */
@Validated
@RestController
@RequestMapping(DotsAndBoxesRoomController.ROOMS_BASE_PATH)
@Tag(name = "Dots and Boxes Rooms", description = "Dots-and-boxes multiplayer rooms")
public class DotsAndBoxesRoomController {

  /** Name of the room-id path variable used by every room endpoint. */
  private static final String ROOM_ID_PATH_VARIABLE = "roomId";

  /**
   * The base path every dots-and-boxes multiplayer endpoint lives under.
   */
  static final String ROOMS_BASE_PATH = "/api/v1/dots-and-boxes/rooms";

  /**
   * The endpoint the stats record of the room creation is published under. Wire contract: must not
   * change — the stats record keeps this exact endpoint string.
   */
  static final String CREATE_GAME_ROOM_ENDPOINT = ROOMS_BASE_PATH + "/create";

  /**
   * The service managing the game rooms.
   */
  private final GameRoomService gameRoomService;

  /**
   * The service checking the moves played in the rooms.
   */
  private final DotsAndBoxesMultiplayerService multiplayerService;

  /**
   * The producer publishing the stats records.
   */
  private final GameRecordProducerService gameRecordProducerService;

  /**
   * Constructs the controller over the room service, the multiplayer service and the producer.
   *
   * @param gameRoomService the service managing the game rooms
   * @param multiplayerService the service checking the moves played in the rooms
   * @param gameRecordProducerService the producer publishing the stats records
   */
  public DotsAndBoxesRoomController(
      GameRoomService gameRoomService,
      DotsAndBoxesMultiplayerService multiplayerService,
      GameRecordProducerService gameRecordProducerService) {

    this.gameRoomService = gameRoomService;
    this.multiplayerService = multiplayerService;
    this.gameRecordProducerService = gameRecordProducerService;
  }

  /**
   * Reads one bounded page of rooms still accepting moves.
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the rooms of the requested page
   */
  @Operation(summary = "Reads one bounded page of rooms still accepting moves")
  @GetMapping
  public ResponseEntity<List<GameResponse.GameRoomResponse>> listRooms(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<GameResponse.GameRoomResponse> rooms =
        PageSlice.slice(
            this.gameRoomService.getAllRooms().stream().map(GameResponse::fromRoom).toList(),
            page,
            size);
    return ResponseEntity.ok(rooms);
  }

  /**
   * Reads one room by its id.
   *
   * @param roomId the id of the room to read
   * @return the room with the given id
   */
  @Operation(summary = "Reads one room by its id")
  @GetMapping(value = "/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> getRoom(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId) {

    return ResponseEntity.ok(GameResponse.fromRoom(this.gameRoomService.getRoom(roomId)));
  }

  /**
   * Creates one room with a fresh board and publishes the stats record of the endpoint. A null
   * body creates no room, publishes no record, and returns 400 (EVT-01).
   *
   * @param dto the payload with the room name and the creator
   * @return the 201 response carrying the created room
   */
  @Operation(
      summary =
          "Creates one room with a fresh board and publishes the stats record of the endpoint. A null")
  @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> createRoom(
      @Valid @RequestBody GameRoomDotsAndBoxesDto dto) {

    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    GameRoom room = this.gameRoomService.createRoom(dto.getGameRoomName());

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ROOM_ENDPOINT, room.getGameRoomId());

    return ResponseEntity.created(URI.create(ROOMS_BASE_PATH + "/" + room.getGameRoomId()))
        .body(GameResponse.fromRoom(room));
  }

  /**
   * Deletes the room with the given id.
   *
   * @param roomId the id of the room to delete
   * @return the 204 response
   */
  @Operation(summary = "Deletes the room with the given id")
  @DeleteMapping(value = "/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteRoom(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId) {

    this.gameRoomService.deleteRoom(roomId);
    return ResponseEntity.noContent().build();
  }

  /**
   * Reads the full board state of one room.
   *
   * @param roomId the id of the room whose board is read
   * @return the board state of the room
   */
  @Operation(summary = "Reads the full board state of one room")
  @GetMapping(value = "/{roomId}/game", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameDetailsDto> getRoomGame(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId) {

    GameRoom room = this.gameRoomService.getRoom(roomId);

    GameDetailsDto gameDetails = this.gameRoomService.getGameDetails(room);

    return ResponseEntity.ok(gameDetails);
  }

  /**
   * Adds the player of the command to the room and returns the room after the join.
   *
   * @param roomId the id of the room to join
   * @param command the player joining the room
   * @return the room after the join
   */
  @Operation(
      summary = "Adds the player of the command to the room and returns the room after the join")
  @PostMapping(value = "/{roomId}/players", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> addPlayer(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody AddPlayerCommand command) {

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(roomId);
    roomPlayerDto.setUserId(command.userId());
    this.gameRoomService.joinRoom(roomPlayerDto);

    GameRoom room = this.gameRoomService.getRoom(roomId);

    return ResponseEntity.ok(GameResponse.fromRoom(room));
  }

  /**
   * Removes the player with the given id from the room and returns the room after the leave.
   *
   * @param roomId the id of the room to leave
   * @param userId the id of the player leaving the room
   * @return the room after the leave
   */
  @Operation(
      summary =
          "Removes the player with the given id from the room and returns the room after the leave")
  @DeleteMapping(value = "/{roomId}/players/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> removePlayer(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @PathVariable("userId") @NotBlank @Size(max = 100) String userId) {

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(roomId);
    roomPlayerDto.setUserId(userId);
    this.gameRoomService.leaveRoom(roomPlayerDto);

    GameRoom room = this.gameRoomService.getRoom(roomId);

    return ResponseEntity.ok(GameResponse.fromRoom(room));
  }

  /**
   * Marks the player of the command ready in the given room (GAME-13): readiness is persisted
   * server-side and the room transitions to READY when both players are ready.
   *
   * @param roomId the id of the room
   * @param command the player marking themselves ready
   * @return the room after marking ready
   */
  @Operation(summary = "Marks the player of the command ready in the given room")
  @PostMapping(value = "/{roomId}/ready", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> markReady(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody AddPlayerCommand command) {

    this.gameRoomService.markReady(roomId, command.userId());

    GameRoom room = this.gameRoomService.getRoom(roomId);

    return ResponseEntity.ok(GameResponse.fromRoom(room));
  }

  /**
   * Closes the room and records the winner of its game.
   *
   * @param roomId the id of the room to close
   * @param command the winner whose username is recorded
   * @return the 204 response
   */
  @Operation(summary = "Closes the room and records the winner of its game")
  @PostMapping(value = "/{roomId}/close", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> closeRoom(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody CloseRoomCommand command) {

    this.gameRoomService.closeRoom(roomId, command.winnerUsername());
    return ResponseEntity.noContent().build();
  }

  /**
   * Checks one edge move against the server-side truth of the room.
   *
   * @param roomId the id of the room the move was played in
   * @param tryDto the room the move is relayed for and the move message itself
   * @return the outcome of the checked move
   */
  @Operation(summary = "Checks one edge move against the server-side truth of the room")
  @PostMapping(value = "/{roomId}/validations", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<DotsAndBoxesResultDto> validateMove(
      @PathVariable(ROOM_ID_PATH_VARIABLE) @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody DotsAndBoxesTryDto tryDto) {

    DotsAndBoxesResultDto dto =
        this.multiplayerService.validateTry(tryDto.getRoom(), tryDto.getMessage());

    return ResponseEntity.ok(dto);
  }
}
