package tictactoe.api;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import platform.common.api.PageSlice;
import tictactoe.dto.GameRoomTicTacToeDto;
import tictactoe.dto.TicTacToeDto;
import tictactoe.dto.TicTacToeGameResponse;
import tictactoe.dto.TicTacToePlayerDto;
import tictactoe.dto.TicTacToeResultDto;
import tictactoe.dto.TicTacToeTryDto;
import tictactoe.kafka.GameRecordProducerService;
import tictactoe.model.TicTacToeGameRoom;
import tictactoe.service.gameroom.TicTacToeGameRoomService;
import tictactoe.service.multiplayer.TicTacToeMultiplayerService;

/**
 * The REST surface of the tic-tac-toe multiplayer game: rooms are listed, created, joined, left,
 * closed and their games checked. The handlers stay thin — the room and the multiplayer services
 * perform all the game logic.
 */
@Validated
@RestController
@RequestMapping("/api/v1/multiplayer/tictactoe")
public class MultiplayerTicTacToeApi {

  /**
   * The base path every tic-tac-toe multiplayer endpoint lives under. Wire contract: must not
   * change.
   */
  static final String GAME_ROOMS_ENDPOINT = "/api/v1/multiplayer/tictactoe/";

  /**
   * The endpoint recorded when a game room is created. Wire contract: must not change — the
   * stats record keeps this exact endpoint string.
   */
  static final String CREATE_GAME_ROOM_ENDPOINT = GAME_ROOMS_ENDPOINT + "create";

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
  public MultiplayerTicTacToeApi(
      TicTacToeGameRoomService gameRoomService,
      TicTacToeMultiplayerService multiplayerService,
      GameRecordProducerService gameRecordProducerService) {

    this.gameRoomService = gameRoomService;
    this.multiplayerService = multiplayerService;
    this.gameRecordProducerService = gameRecordProducerService;
  }

  /**
   * Returns every active game room.
   *
   * @return the list of active rooms
   */
  @GetMapping
  public ResponseEntity<List<TicTacToeGameResponse.TicTacToeGameRoomResponse>> getAllGameRoom(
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
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> getGameRoom(
      @PathVariable @NotBlank @Size(max = 100) String gameRoomId) {

    return ResponseEntity.ok(
        TicTacToeGameResponse.fromRoom(gameRoomService.getGameRoom(gameRoomId)));
  }

  /**
   * Creates a new tic-tac-toe game room and records the creation. A null body creates no room,
   * publishes no record, and returns 400 (EVT-01: one SUCCESS record per actual creation).
   *
   * @param dto the room creation payload
   * @return the created room
   */
  @PostMapping(value = "/create", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> createGameRoomTicTacToe(
      @Valid @RequestBody GameRoomTicTacToeDto dto) {

    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    TicTacToeGameRoom room = gameRoomService.createTicTacToeGameRoom(dto.getGameRoomName());

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ROOM_ENDPOINT);

    return ResponseEntity.created(URI.create(GAME_ROOMS_ENDPOINT + room.getGameRoomId()))
        .body(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Deletes one game room by its id.
   *
   * @param gameRoomId the id of the room to delete
   */
  @DeleteMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public void deleteGameRoom(@PathVariable @NotBlank @Size(max = 100) String gameRoomId) {

    gameRoomService.deleteGameRoom(gameRoomId);
  }

  /**
   * Returns the game of one room by the room's id.
   *
   * @param roomId the id of the room whose game to load
   * @return the game of the given room
   */
  @GetMapping(value = "/room/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse> getGameByRoom(
      @PathVariable @NotBlank @Size(max = 100) String roomId) {

    TicTacToeGameRoom room = gameRoomService.getGameRoom(roomId);
    return ResponseEntity.ok(TicTacToeGameResponse.from(room.getGame()));
  }

  /**
   * Adds the player of the payload to the given room and returns the updated room.
   *
   * @param roomPlayerDto the room and the player joining it
   * @return the updated room
   */
  @PutMapping(value = "/join", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> joinGameRoom(
      @Valid @RequestBody TicTacToePlayerDto roomPlayerDto) {

    gameRoomService.joinGameRoom(roomPlayerDto);

    TicTacToeGameRoom room = gameRoomService.getGameRoom(roomPlayerDto.getGameRoomId());
    return ResponseEntity.ok(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Removes the player of the payload from the given room and returns the updated room.
   *
   * @param roomPlayerDto the room and the player leaving it
   * @return the updated room
   */
  @PutMapping(value = "/leave", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeGameResponse.TicTacToeGameRoomResponse> leaveGameRoom(
      @Valid @RequestBody TicTacToePlayerDto roomPlayerDto) {

    gameRoomService.leaveGameRoom(roomPlayerDto);

    TicTacToeGameRoom room = gameRoomService.getGameRoom(roomPlayerDto.getGameRoomId());
    return ResponseEntity.ok(TicTacToeGameResponse.fromRoom(room));
  }

  /**
   * Closes the given room and records the winner's username on its game.
   *
   * @param roomId the id of the room to close
   * @param username the winner whose username is recorded
   */
  @PutMapping(
      value = "/gameroom/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public void updateGameRoom(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    gameRoomService.updateGameRoom(roomId, username);
  }

  /**
   * Checks one played move against the server-side truth and returns the authoritative result.
   *
   * @param tryDto the room the move was played in and the move itself
   * @return the result of the checked move
   */
  @PostMapping(value = "/checkgame", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<TicTacToeResultDto> checkGame(@Valid @RequestBody TicTacToeTryDto tryDto) {

    TicTacToeGameRoom room = tryDto.getRoom();
    TicTacToeDto message = tryDto.getMessage();

    TicTacToeResultDto result = multiplayerService.checkGame(room, message);
    return ResponseEntity.ok(result);
  }
}
