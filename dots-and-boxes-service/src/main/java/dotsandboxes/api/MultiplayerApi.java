package dotsandboxes.api;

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
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import platform.common.api.PageSlice;

/**
 * The REST surface over the dots-and-boxes rooms: rooms are listed, read, created, joined, left,
 * closed and their boards are read. The handlers stay thin — the room and the multiplayer
 * services perform all the game logic.
 */
@Validated
@RestController
@RequestMapping("/api/v1/multiplayer/dotsandboxes")
public class MultiplayerApi {

  /**
   * The prefix of the endpoint every stats record is published under.
   */
  static final String GAME_ROOMS_ENDPOINT = "/api/v1/multiplayer/dotsandboxes/";

  /**
   * The endpoint the stats record of the room creation is published under.
   */
  static final String CREATE_GAME_ROOM_ENDPOINT = GAME_ROOMS_ENDPOINT + "create";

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
  public MultiplayerApi(
      GameRoomService gameRoomService,
      DotsAndBoxesMultiplayerService multiplayerService,
      GameRecordProducerService gameRecordProducerService) {

    this.gameRoomService = gameRoomService;
    this.multiplayerService = multiplayerService;
    this.gameRecordProducerService = gameRecordProducerService;
  }

  /**
   * Reads every room still accepting moves.
   *
   * @return the active rooms
   */
  @GetMapping
  public ResponseEntity<List<GameResponse.GameRoomResponse>> getAllGameRoom(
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
   * @param gameRoomId the id of the room to read
   * @return the room with the given id
   */
  @GetMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> getGameRoom(
      @PathVariable @NotBlank @Size(max = 100) String gameRoomId) {

    return ResponseEntity.ok(GameResponse.fromRoom(this.gameRoomService.getGameRoom(gameRoomId)));
  }

  /**
   * Creates one room with a fresh board and publishes the stats record of the endpoint. A null
   * body creates no room, publishes no record, and returns 400 (EVT-01).
   *
   * @param dto the payload with the room name and the creator
   * @return the created room
   */
  @PostMapping(value = "/create", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> createGameRoom(
      @Valid @RequestBody GameRoomDotsAndBoxesDto dto) {

    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    GameRoom room = this.gameRoomService.createTicTacToeGameRoom(dto.getGameRoomName());

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ROOM_ENDPOINT);

    return ResponseEntity.created(URI.create(GAME_ROOMS_ENDPOINT + room.getGameRoomId()))
        .body(GameResponse.fromRoom(room));
  }

  /**
   * Deletes the room with the given id.
   *
   * @param gameRoomId the id of the room to delete
   */
  @DeleteMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public void deleteGameRoom(@PathVariable @NotBlank @Size(max = 100) String gameRoomId) {

    this.gameRoomService.deleteGameRoom(gameRoomId);
  }

  /**
   * Reads the full board state of one room.
   *
   * @param roomId the id of the room whose board is read
   * @return the board state of the room
   */
  @GetMapping(value = "/room/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameDetailsDto> getGameByRoom(
      @PathVariable @NotBlank @Size(max = 100) String roomId) {

    GameRoom room = this.gameRoomService.getGameRoom(roomId);

    GameDetailsDto gameDetails = this.gameRoomService.getGameDetails(room);

    return ResponseEntity.ok(gameDetails);
  }

  /**
   * Adds the player of the payload to the room and returns the room after the join.
   *
   * @param roomPlayerDto the room and the player joining it
   * @return the room after the join
   */
  @PutMapping(value = "/join", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> joinGameRoom(
      @Valid @RequestBody DotsAndBoxesPlayerDto roomPlayerDto) {

    this.gameRoomService.joinGameRoom(roomPlayerDto);
    GameRoom room = this.gameRoomService.getGameRoom(roomPlayerDto.getGameRoomId());

    return new ResponseEntity<>(GameResponse.fromRoom(room), HttpStatus.OK);
  }

  /**
   * Removes the player of the payload from the room and returns the room after the leave.
   *
   * @param roomPlayerDto the room and the player leaving it
   * @return the room after the leave
   */
  @PutMapping(value = "/leave", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameResponse.GameRoomResponse> leaveGameRoom(
      @Valid @RequestBody DotsAndBoxesPlayerDto roomPlayerDto) {

    this.gameRoomService.leaveGameRoom(roomPlayerDto);
    GameRoom room = this.gameRoomService.getGameRoom(roomPlayerDto.getGameRoomId());

    return new ResponseEntity<>(GameResponse.fromRoom(room), HttpStatus.OK);
  }

  /**
   * Closes the room and records the winner of its game.
   *
   * @param roomId the id of the room to close
   * @param username the username of the winner
   */
  @PutMapping(
      value = "/gameroom/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public void updateGameRoom(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    this.gameRoomService.updateGameRoom(roomId, username);
  }

  /**
   * Checks one edge move against the server-side truth of the room.
   *
   * @param tryDto the room the move is relayed for and the move message itself
   * @return the outcome of the checked move
   */
  @PostMapping(value = "/checkgame", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<DotsAndBoxesResultDto> checkGame(
      @Valid @RequestBody DotsAndBoxesTryDto tryDto) {

    DotsAndBoxesResultDto dto =
        this.multiplayerService.checkGame(tryDto.getRoom(), tryDto.getMessage());

    return new ResponseEntity<>(dto, HttpStatus.OK);
  }
}
