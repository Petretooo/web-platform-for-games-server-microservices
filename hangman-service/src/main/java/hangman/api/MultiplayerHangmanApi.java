package hangman.api;

import hangman.client.UserServiceClient;
import hangman.dto.GameRoomDto;
import hangman.dto.GameRoomHangmanDto;
import hangman.dto.GameRoomInfoDto;
import hangman.dto.GameRoomPlayerDto;
import hangman.dto.GameRoomResultsDto;
import hangman.dto.GameRoomTryDto;
import hangman.dto.GameRoomTryInfoDto;
import hangman.dto.HangmanGameResponse;
import hangman.dto.RoomUserDto;
import hangman.dto.User;
import hangman.kafka.GameRecordProducerService;
import hangman.model.HangmanGameRoom;
import hangman.service.game.HangmanGameService;
import hangman.service.gameroom.HangmanGameRoomService;
import hangman.service.multiplayer.HangmanMultiplayerService;
import hangman.util.GameMode;
import hangman.util.UserServiceException;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import platform.common.api.PageSlice;
import platform.common.security.AuthenticatedUser;

/**
 * The REST surface of the multiplayer hangman game: rooms are listed, created, joined, left and
 * closed, and the players read their room state, try letters and check the match result. The
 * handlers stay thin — the room and the multiplayer services perform all the game logic.
 *
 * <p>The four room endpoints that act on behalf of one player (game, used letters, try, alphabet)
 * share the same two steps — resolve the player through the user service, then find the player
 * slot inside the room — extracted here into {@link #fetchUserByName(String)} and
 * {@link #findRoomPlayer(GameRoomInfoDto, String)}.
 */
@Validated
@RestController
@RequestMapping("/api/v1/multiplayer/hangman")
@RequiredArgsConstructor
public class MultiplayerHangmanApi {

  /**
   * The base path every multiplayer hangman endpoint lives under. Wire contract: must not change.
   */
  static final String ENDPOINT = "/api/v1/multiplayer/hangman/";

  /**
   * The endpoint recorded when a game room is created. Wire contract: must not change — the stats
   * record keeps this exact (double-slashed) endpoint string.
   */
  static final String CREATE_GAME_ROOM_ENDPOINT = ENDPOINT + "/create";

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
   * Returns every active game room with its full state.
   *
   * @return the list of active rooms
   */
  @GetMapping
  public ResponseEntity<List<GameRoomInfoDto>> getAllGameRoom(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<HangmanGameRoom> game = this.gameRoomService.getAllRooms();
    List<GameRoomInfoDto> infoDtos =
        PageSlice.slice(
            game.stream()
                .map(room -> this.gameRoomService.mapGameRoomToDto(room))
                .collect(Collectors.toList()),
            page,
            size);

    return ResponseEntity.ok(infoDtos);
  }

  /**
   * Returns one game room by its id with its full state.
   *
   * @param gameRoomId the id of the room to load
   * @return the room with the given id
   */
  @GetMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> getGameRoom(
      @PathVariable @NotBlank @Size(max = 100) String gameRoomId) {

    GameRoomInfoDto info = this.gameRoomService.getGameRoomInfo(gameRoomId);

    return ResponseEntity.ok(info);
  }

  /**
   * Creates a new hangman room, records the creation and returns the created room state. A null
   * body creates no room, publishes no record, and returns 400 (GAME-08).
   *
   * @param dto the room creation payload
   * @return the created room state
   */
  @PostMapping(value = "/create", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> createGameRoomHangman(
      @Valid @RequestBody GameRoomHangmanDto dto) {

    // GAME-08: no payload means no room and no success event.
    if (dto == null) {
      return ResponseEntity.badRequest().build();
    }

    HangmanGameRoom room = this.gameRoomService.createHangmanGameRoom(dto.getGameRoomName());

    GameRoomInfoDto info = this.gameRoomService.mapGameRoomToDto(room);

    gameRecordProducerService.sendGameRecord(CREATE_GAME_ROOM_ENDPOINT, GameMode.MULTIPLAYER);
    return ResponseEntity.created(URI.create(ENDPOINT + room.getGameRoomId())).body(info);
  }

  /**
   * Deletes one game room by its id.
   *
   * @param gameRoomId the id of the room to delete
   */
  @DeleteMapping(value = "/{gameRoomId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public void deleteGameRoom(@PathVariable @NotBlank @Size(max = 100) String gameRoomId) {

    this.gameRoomService.deleteGameRoom(gameRoomId);
  }

  /**
   * Returns the game of the player with the given username inside one room.
   *
   * @param roomId the id of the room whose game to load
   * @param username the username of the player
   * @return the game of the player
   */
  @GetMapping(
      value = "/room/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<HangmanGameResponse> getGameByRoom(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(roomId);
    User user = fetchUserByName(username);
    if (user == null || user.getUserId() == null) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.NOT_FOUND, "Player not found");
    }
    String userId = user.getUserId();
    RoomUserDto userDto = requireRoomPlayer(infoDto, userId);

    return ResponseEntity.ok(HangmanGameResponse.from(userDto.getGameInfo()));
  }

  /**
   * Returns the letters the player with the given username has already used inside one room.
   *
   * @param roomId the id of the room the player plays in
   * @param username the username of the player
   * @return the letters used by the player
   */
  @GetMapping(
      value = "/room/letters/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<String>> getGameUsedLetters(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(roomId);
    User user = fetchUserByName(username);
    if (user == null || user.getUserId() == null) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.NOT_FOUND, "Player not found");
    }
    String userId = user.getUserId();
    RoomUserDto userDto = requireRoomPlayer(infoDto, userId);

    List<String> letters = gameService.getusedLettersArray(userDto.getGameInfo().getId());

    return ResponseEntity.ok(letters);
  }

  /**
   * Enters one letter on behalf of the player with the given username inside one room.
   *
   * @param roomId the id of the room the player plays in
   * @param username the username of the player
   * @param letter the letter entered into the player's game
   */
  @PutMapping(
      value = "/room/try/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public void makeTry(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username,
      @RequestParam("letter") @NotBlank @Size(max = 1) String letter) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(roomId);
    User user = fetchUserByName(username);
    if (user == null || user.getUserId() == null) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.NOT_FOUND, "Player not found");
    }
    String userId = user.getUserId();
    RoomUserDto userDto = requireRoomPlayer(infoDto, userId);

    gameService.enterCharacter(userDto.getGameInfo().getId(), letter);
  }

  /**
   * Returns the letters the player with the given username has not used yet inside one room.
   *
   * @param roomId the id of the room the player plays in
   * @param username the username of the player
   * @return the unused letters of the player
   */
  @GetMapping(
      value = "/room/alphabet/{roomId}/username/{username}",
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<Character>> getGameRoomAlphabet(
      @PathVariable @NotBlank @Size(max = 100) String roomId,
      @PathVariable @NotBlank @Size(max = 20) String username) {

    // SEC-01: the actor is the verified principal, never the path username.
    AuthenticatedUser.requireUsernameEquals(username);

    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(roomId);
    User user = fetchUserByName(username);
    if (user == null || user.getUserId() == null) {
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.NOT_FOUND, "Player not found");
    }
    String userId = user.getUserId();
    RoomUserDto userDto = requireRoomPlayer(infoDto, userId);

    return ResponseEntity.ok(this.gameService.getUnusedCharacters(userDto.getGameInfo().getId()));
  }

  /**
   * Adds the player of the payload to the given room and returns the updated room state.
   *
   * @param roomPlayerDto the room and the player joining it
   * @return the updated room state
   */
  @PutMapping(value = "/join", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> joinGameRoom(
      @Valid @RequestBody GameRoomPlayerDto roomPlayerDto) {

    this.gameRoomService.joinGameRoom(roomPlayerDto);
    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(roomPlayerDto.getGameRoomId());

    return new ResponseEntity<>(infoDto, HttpStatus.OK);
  }

  /**
   * Removes the player of the payload from the given room and returns the updated room state.
   *
   * @param roomPlayerDto the room and the player leaving it
   * @return the updated room state
   */
  @PutMapping(value = "/leave", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<GameRoomInfoDto> leaveGameRoom(
      @Valid @RequestBody GameRoomPlayerDto roomPlayerDto) {

    this.gameRoomService.leaveGameRoom(roomPlayerDto);
    GameRoomInfoDto infoDto = this.gameRoomService.getGameRoomInfo(roomPlayerDto.getGameRoomId());

    return new ResponseEntity<>(infoDto, HttpStatus.OK);
  }

  /**
   * Checks the relayed room state and try and returns the recorded match result.
   *
   * @param gameRoomDto the room state and the try travelling together over the relay
   * @return the match result
   */
  @PostMapping(value = "/check/game")
  public ResponseEntity<GameRoomResultsDto> checkGameRoom(
      @Valid @RequestBody GameRoomDto gameRoomDto) {

    GameRoomInfoDto gameRoomInfoDto = gameRoomDto.getGameRoomInfoDto();
    GameRoomTryDto gameRoomTryDto = gameRoomDto.getGameRoomTryDto();

    GameRoomResultsDto gameRoomResultsDto =
        this.hangmanMultiplayerService.checkGameRoom(gameRoomInfoDto, gameRoomTryDto);

    return new ResponseEntity<>(gameRoomResultsDto, HttpStatus.OK);
  }

  /**
   * Records the relayed try inside the room and returns the updated room state.
   *
   * @param gameRoomTryInfoDto the room and the try made inside it
   * @return the updated room state
   */
  @PostMapping(value = "/make/try")
  public ResponseEntity<GameRoomInfoDto> makeTryGame(
      @Valid @RequestBody GameRoomTryInfoDto gameRoomTryInfoDto) {

    String gameRoomId = gameRoomTryInfoDto.getGameRoomId();
    GameRoomTryDto gameRoomTryDto = gameRoomTryInfoDto.getGameRoomTryDto();

    GameRoomInfoDto gameRoomResultsDto =
        this.hangmanMultiplayerService.makeTry(gameRoomId, gameRoomTryDto);

    return new ResponseEntity<>(gameRoomResultsDto, HttpStatus.OK);
  }

  private User fetchUserByName(String username) {
    try {
      return userServiceClient.findByUsername(username);
    } catch (Exception e) {
      throw new UserServiceException(e.getMessage());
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
      throw new org.springframework.web.server.ResponseStatusException(
          HttpStatus.NOT_FOUND, "Player not found in this room");
    }
    return player;
  }
}
