package com.platform.hangman.web;

import com.platform.common.api.PageSlice;
import com.platform.common.security.AuthenticatedUser;
import com.platform.hangman.client.UserServiceClient;
import com.platform.hangman.dto.AddPlayerCommand;
import com.platform.hangman.dto.GameRoomDto;
import com.platform.hangman.dto.GameRoomHangmanDto;
import com.platform.hangman.dto.GameRoomInfoDto;
import com.platform.hangman.dto.GameRoomResultDto;
import com.platform.hangman.dto.GameRoomTryDto;
import com.platform.hangman.dto.GameRoomTryInfoDto;
import com.platform.hangman.dto.HangmanGameResponse;
import com.platform.hangman.dto.HangmanPlayerDto;
import com.platform.hangman.dto.RoomUserDto;
import com.platform.hangman.dto.SubmitMoveCommand;
import com.platform.hangman.dto.User;
import com.platform.hangman.kafka.GameRecordProducerService;
import com.platform.hangman.model.HangmanGameRoom;
import com.platform.hangman.service.game.HangmanGameService;
import com.platform.hangman.service.gameroom.HangmanGameRoomService;
import com.platform.hangman.service.multiplayer.HangmanMultiplayerService;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.UserServiceException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/**
 * The REST surface of the multiplayer hangman game, {@code /api/v1/hangman/rooms}: rooms are
 * listed, created, joined and left, players read their room state and play moves, and the relay
 * validates and records tries. The handlers stay thin — the room and the multiplayer services
 * perform all the game logic.
 *
 * <p>The four player-scoped endpoints (game, moves, try, alphabet) share the same two steps —
 * resolve the player through the user service, then find the player slot inside the room —
 * extracted here into {@link #loadUserByUsername(String)} and
 * {@link #findRoomPlayer(GameRoomInfoDto, String)}.
 */
@Validated
@RestController
@RequestMapping(HangmanRoomController.ROOMS_BASE_PATH)
@RequiredArgsConstructor
@Tag(name = "Hangman Rooms", description = "Hangman multiplayer rooms")
public class HangmanRoomController {

  /**
   * The base path every multiplayer hangman endpoint lives under.
   */
  static final String ROOMS_BASE_PATH = "/api/v1/hangman/rooms";

  /**
   * The endpoint recorded when a game room is created. Wire contract: must not change — the stats
   * record keeps this exact (double-slashed) endpoint string.
   */
  static final String CREATE_GAME_ROOM_ENDPOINT = ROOMS_BASE_PATH + "/create";

  /**
   * The service managing the multiplayer hangman rooms.
   */
  private final HangmanGameRoomService gameRoomService;

  /**
   * The service managing the standalone hangman games inside the rooms.
   */
  private final HangmanGameService gameService;

  /**
   * The service checking the played tries and recording the match result.
   */
  private final HangmanMultiplayerService hangmanMultiplayerService;

  /**
   * The template used to resolve users by username.
   */
  private final UserServiceClient userServiceClient;

  /**
   * The producer publishing the game-stats records.
   */
  private final GameRecordProducerService gameRecordProducerService;

  /**
   * Returns one bounded page of active game rooms with their full state.
   *
   * @param page the 1-based page number
   * @param size the page size
   * @return the rooms of the requested page
   */
  @Operation(summary = "Returns one bounded page of active game rooms with their full state")
  @GetMapping
  public ResponseEntity<List<GameRoomInfoDto>> listRooms(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<HangmanGameRoom> rooms = this.gameRoomService.getAllRooms();
    List<GameRoomInfoDto> infoDtos =
        PageSlice.slice(
            rooms.stream()
                .map(room -> this.gameRoomService.toGameRoomInfoDto(room))
                .collect(Collectors.toList()),
            page,
            size);

    return ResponseEntity.ok(infoDtos);
  }

  /**
   * Returns one game room by its id with its full state.
   *
   * @param roomId the id of the room to load
   * @return the room with the given id
   */
  @Operation(summary = "Returns one game room by its id with its full state")
  @GetMapping(value = "/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> getRoom(
      @PathVariable @NotBlank @Size(max = 100) String roomId) {

    return ResponseEntity.ok(this.gameRoomService.getRoomInfo(roomId));
  }

  /**
   * Creates a new hangman room, records the creation and returns the created room state. A null
   * body creates no room, publishes no record, and returns 400 (GAME-08).
   *
   * @param dto the room creation payload
   * @return the 201 response carrying the created room state
   */
  @Operation(
      summary =
          "Creates a new hangman room, records the creation and returns the created room state. A null")
  @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> createRoom(@Valid @RequestBody GameRoomHangmanDto dto) {

    // GAME-08: no payload means no room and no success event.
    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    HangmanGameRoom room = this.gameRoomService.createRoom(dto.getGameRoomName());

    GameRoomInfoDto info = this.gameRoomService.toGameRoomInfoDto(room);

    gameRecordProducerService.sendGameRecord(
        CREATE_GAME_ROOM_ENDPOINT, GameMode.MULTIPLAYER, room.getGameRoomId());
    return ResponseEntity.created(URI.create(ROOMS_BASE_PATH + "/" + room.getGameRoomId()))
        .body(info);
  }

  /**
   * Deletes one game room by its id.
   *
   * @param roomId the id of the room to delete
   * @return the 204 response
   */
  @Operation(summary = "Deletes one game room by its id")
  @DeleteMapping(value = "/{roomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> deleteRoom(@PathVariable @NotBlank @Size(max = 100) String roomId) {

    this.gameRoomService.deleteRoom(roomId);
    return ResponseEntity.noContent().build();
  }

  /**
   * Adds the player of the command to the given room and returns the updated room state.
   *
   * @param roomId the id of the room to join
   * @param command the player joining the room
   * @return the updated room state
   */
  @Operation(
      summary =
          "Adds the player of the command to the given room and returns the updated room state")
  @PostMapping(value = "/{roomId}/players", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> addPlayer(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody AddPlayerCommand command) {

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(roomId);
    roomPlayerDto.setUserId(command.userId());
    this.gameRoomService.joinRoom(roomPlayerDto);

    return ResponseEntity.ok(this.gameRoomService.getRoomInfo(roomId));
  }

  /**
   * Removes the player with the given id from the given room and returns the updated room state.
   *
   * @param roomId the id of the room to leave
   * @param userId the id of the player leaving the room
   * @return the updated room state
   */
  @Operation(
      summary =
          "Removes the player with the given id from the given room and returns the updated room state")
  @DeleteMapping(value = "/{roomId}/players/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> removePlayer(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 100) String userId) {

    HangmanPlayerDto roomPlayerDto = new HangmanPlayerDto();
    roomPlayerDto.setGameRoomId(roomId);
    roomPlayerDto.setUserId(userId);
    this.gameRoomService.leaveRoom(roomPlayerDto);

    return ResponseEntity.ok(this.gameRoomService.getRoomInfo(roomId));
  }

  /**
   * Marks the player of the command ready in the given room (GAME-13): readiness is persisted
   * server-side and the room transitions to READY when both players are ready.
   *
   * @param roomId the id of the room
   * @param command the player marking themselves ready
   * @return the updated room state
   */
  @Operation(summary = "Marks the player of the command ready in the given room")
  @PostMapping(value = "/{roomId}/ready", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> markReady(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody AddPlayerCommand command) {

    this.gameRoomService.markReady(roomId, command.userId());

    return ResponseEntity.ok(this.gameRoomService.getRoomInfo(roomId));
  }

  /**
   * Returns the game of the player with the given username inside one room.
   *
   * @param roomId the id of the room whose game to load
   * @param username the username of the player
   * @return the game of the player
   */
  @Operation(summary = "Returns the game of the player with the given username inside one room")
  @GetMapping(
      value = "/{roomId}/players/{username}/game",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<HangmanGameResponse> getPlayerGame(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    RoomUserDto userDto = requirePlayer(roomId, username);

    return ResponseEntity.ok(HangmanGameResponse.from(userDto.getGameInfo()));
  }

  /**
   * Returns the letters the player with the given username has already used inside one room.
   *
   * @param roomId the id of the room the player plays in
   * @param username the username of the player
   * @return the letters used by the player
   */
  @Operation(
      summary =
          "Returns the letters the player with the given username has already used inside one room")
  @GetMapping(
      value = "/{roomId}/players/{username}/moves",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> listPlayerMoves(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    RoomUserDto userDto = requirePlayer(roomId, username);

    return ResponseEntity.ok(gameService.getUsedLetters(userDto.getGameInfo().getId()));
  }

  /**
   * Enters one letter on behalf of the player with the given username inside one room.
   *
   * @param roomId the id of the room the player plays in
   * @param username the username of the player
   * @param command the letter entered into the player's game
   * @return the 204 response
   */
  @Operation(
      summary = "Enters one letter on behalf of the player with the given username inside one room")
  @PostMapping(
      value = "/{roomId}/players/{username}/moves",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Void> submitPlayerMove(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username,
      @Valid @RequestBody SubmitMoveCommand command) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    RoomUserDto userDto = requirePlayer(roomId, username);

    gameService.submitLetter(userDto.getGameInfo().getId(), command.letter());
    return ResponseEntity.noContent().build();
  }

  /**
   * Returns the letters the player with the given username has not used yet inside one room.
   *
   * @param roomId the id of the room the player plays in
   * @param username the username of the player
   * @return the unused letters of the player
   */
  @Operation(
      summary =
          "Returns the letters the player with the given username has not used yet inside one room")
  @GetMapping(
      value = "/{roomId}/players/{username}/alphabet",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Character>> getPlayerAlphabet(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    RoomUserDto userDto = requirePlayer(roomId, username);

    return ResponseEntity.ok(this.gameService.getUnusedLetters(userDto.getGameInfo().getId()));
  }

  /**
   * Checks the relayed room state and try and returns the recorded match result.
   *
   * @param roomId the id of the room the relayed try belongs to
   * @param gameRoomDto the room state and the try travelling together over the relay
   * @return the match result
   */
  @Operation(
      summary = "Checks the relayed room state and try and returns the recorded match result")
  @PostMapping(value = "/{roomId}/validations", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomResultDto> validateMove(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody GameRoomDto gameRoomDto) {

    GameRoomInfoDto gameRoomInfoDto = gameRoomDto.getGameRoomInfoDto();
    GameRoomTryDto gameRoomTryDto = gameRoomDto.getGameRoomTryDto();

    GameRoomResultDto gameRoomResultsDto =
        this.hangmanMultiplayerService.validateTry(gameRoomInfoDto, gameRoomTryDto);

    return new ResponseEntity<>(gameRoomResultsDto, HttpStatus.OK);
  }

  /**
   * Records the relayed try inside the room and returns the updated room state.
   *
   * @param roomId the id of the room the relayed try belongs to
   * @param gameRoomTryInfoDto the room and the try made inside it
   * @return the updated room state
   */
  @Operation(summary = "Records the relayed try inside the room and returns the updated room state")
  @PostMapping(value = "/{roomId}/moves", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> recordMove(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @Valid @RequestBody GameRoomTryInfoDto gameRoomTryInfoDto) {

    GameRoomTryDto gameRoomTryDto = gameRoomTryInfoDto.getGameRoomTryDto();

    GameRoomInfoDto gameRoomResultsDto =
        this.hangmanMultiplayerService.recordTry(roomId, gameRoomTryDto);

    return new ResponseEntity<>(gameRoomResultsDto, HttpStatus.OK);
  }

  private RoomUserDto requirePlayer(String roomId, String username) {

    GameRoomInfoDto infoDto = this.gameRoomService.getRoomInfo(roomId);
    User user = loadUserByUsername(username);
    if (user == null || user.getUserId() == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");
    }
    return requireRoomPlayer(infoDto, user.getUserId());
  }

  private User loadUserByUsername(String username) {
    try {
      return userServiceClient.findByUsername(username);
    } catch (HttpStatusCodeException exception) {
      if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found", exception);
      }
      throw new UserServiceException(exception.getMessage(), exception);
    } catch (RestClientException exception) {
      throw new UserServiceException(exception.getMessage(), exception);
    }
  }

  private RoomUserDto findRoomPlayer(GameRoomInfoDto infoDto, String userId) {

    // GAME-07: missing/foreign participants are a controlled rejection,
    // not a NoSuchElementException or NPE on an empty slot.
    if (infoDto == null || userId == null) {
      return null;
    }

    return Arrays.asList(infoDto.getFirstUser(), infoDto.getSecondUser()).stream()
        .filter(player -> player != null && userId.equalsIgnoreCase(player.getUserId()))
        .findFirst()
        .orElse(null);
  }

  private RoomUserDto requireRoomPlayer(GameRoomInfoDto infoDto, String userId) {

    RoomUserDto player = findRoomPlayer(infoDto, userId);
    if (player == null || player.getGameInfo() == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found in this room");
    }
    return player;
  }
}
