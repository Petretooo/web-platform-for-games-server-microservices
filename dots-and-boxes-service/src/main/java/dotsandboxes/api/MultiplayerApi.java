package dotsandboxes.api;

import dotsandboxes.dto.DotsAndBoxesPlayerDto;
import dotsandboxes.dto.DotsAndBoxesResultDto;
import dotsandboxes.dto.DotsAndBoxesTryDto;
import dotsandboxes.dto.GameDetailsDto;
import dotsandboxes.dto.GameRoomDotsAndBoxesDto;
import dotsandboxes.kafka.GameRecordProducerService;
import dotsandboxes.model.GameRoom;
import dotsandboxes.service.gameroom.GameRoomService;
import dotsandboxes.service.multiplayer.DotsAndBoxesMultiplayerService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the dots-and-boxes rooms: rooms are listed, read, created, joined, left,
 * closed and their boards are read. The handlers stay thin — the room and the multiplayer
 * services perform all the game logic.
 */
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
  public ResponseEntity<List<GameRoom>> getAllGameRoom() {

    List<GameRoom> games = this.gameRoomService.getAllRooms();

    return ResponseEntity.ok(games);
  }

  /**
   * Reads one room by its id.
   *
   * @param gameRoomId the id of the room to read
   * @return the room with the given id
   */
  @GetMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoom> getGameRoom(@PathVariable String gameRoomId) {

    GameRoom room = this.gameRoomService.getGameRoom(gameRoomId);

    return ResponseEntity.ok(room);
  }

  /**
   * Creates one room with a fresh board and publishes the stats record of the endpoint. A null
   * body creates no room, publishes no record, and returns 400 (EVT-01).
   *
   * @param dto the payload with the room name and the creator
   * @return the created room
   */
  @PostMapping(value = "/create", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoom> createGameRoom(@RequestBody GameRoomDotsAndBoxesDto dto) {

    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    GameRoom room = this.gameRoomService.createTicTacToeGameRoom(dto.getGameRoomName());

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ROOM_ENDPOINT);

    return new ResponseEntity<>(room, HttpStatus.CREATED);
  }

  /**
   * Deletes the room with the given id.
   *
   * @param gameRoomId the id of the room to delete
   */
  @DeleteMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public void deleteGameRoom(@PathVariable String gameRoomId) {

    this.gameRoomService.deleteGameRoom(gameRoomId);
  }

  /**
   * Reads the full board state of one room.
   *
   * @param roomId the id of the room whose board is read
   * @return the board state of the room
   */
  @GetMapping(value = "/room/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameDetailsDto> getGameByRoom(@PathVariable String roomId) {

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
  public ResponseEntity<GameRoom> joinGameRoom(@RequestBody DotsAndBoxesPlayerDto roomPlayerDto) {

    this.gameRoomService.joinGameRoom(roomPlayerDto);
    GameRoom room = this.gameRoomService.getGameRoom(roomPlayerDto.getGameRoomId());

    return new ResponseEntity<>(room, HttpStatus.OK);
  }

  /**
   * Removes the player of the payload from the room and returns the room after the leave.
   *
   * @param roomPlayerDto the room and the player leaving it
   * @return the room after the leave
   */
  @PutMapping(value = "/leave", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoom> leaveGameRoom(@RequestBody DotsAndBoxesPlayerDto roomPlayerDto) {

    this.gameRoomService.leaveGameRoom(roomPlayerDto);
    GameRoom room = this.gameRoomService.getGameRoom(roomPlayerDto.getGameRoomId());

    return new ResponseEntity<>(room, HttpStatus.OK);
  }

  /**
   * Closes the room and records the winner of its game.
   *
   * @param roomId the id of the room to close
   * @param username the username of the winner
   */
  @GetMapping(
      value = "/gameroom/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public void updateGameRoom(@PathVariable String roomId, @PathVariable String username) {

    this.gameRoomService.updateGameRoom(roomId, username);
  }

  /**
   * Checks one edge move against the server-side truth of the room.
   *
   * @param tryDto the room the move is relayed for and the move message itself
   * @return the outcome of the checked move
   */
  @PostMapping(value = "/checkgame", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<DotsAndBoxesResultDto> checkGame(@RequestBody DotsAndBoxesTryDto tryDto) {

    DotsAndBoxesResultDto dto =
        this.multiplayerService.checkGame(tryDto.getRoom(), tryDto.getMessage());

    return new ResponseEntity<>(dto, HttpStatus.OK);
  }
}
