package com.platform.dotsandboxes.service.gameroom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.client.UserServiceClient;
import com.platform.dotsandboxes.dto.DotsAndBoxesPlayerDto;
import com.platform.dotsandboxes.dto.User;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.model.Player;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import com.platform.dotsandboxes.service.game.GameService;
import com.platform.dotsandboxes.util.GameTitle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

public class GameRoomServiceImplTest {

  private static final String FIRST_USER_ID = "firstUserId";
  private static final String FIRST_USER = "firstUser";
  private static final String FIRST_USER_EMAIL = "firstUserEmail";
  private static final String FIRST_USER_PASSWORD = "firstUserPassword";

  private static final String SECOND_USER_ID = "secondUserId";
  private static final String SECOND_USER = "secondUser";
  private static final String SECOND_USER_EMAIL = "secondUserEmail";
  private static final String SECOND_USER_PASSWORD = "secondUserPassword";

  private static final String GAME_ID = "game-1";

  @Mock private DotsAndBoxesGameRoomRepository gameRoomRepository;

  @Mock private BoxRepository boxRepository;

  @Mock private EdgeRepository edgeRepository;

  @Mock private DotsAndBoxesGameRepository gameRepository;

  @Mock private GameService gameService;

  @Mock private UserServiceClient userServiceClient;

  @InjectMocks private GameRoomServiceImpl service;

  @BeforeEach
  public void setup() {
    MockitoAnnotations.openMocks(this);
  }

  @AfterEach
  public void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void authenticateAs(String username) {
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(username, null, List.of()));
  }

  @Test
  public void shouldGetAllRooms() {

    List<GameRoom> rooms = new ArrayList<>();
    when(gameRoomRepository.findByActiveTrue()).thenReturn(rooms);

    List<GameRoom> result = service.getAllRooms();

    assertEquals(rooms, result);
    verify(gameRoomRepository).findByActiveTrue();
  }

  @Test
  public void shouldGetGameRoom() {

    String gameRoomId = "room1";
    GameRoom gameRoom = new GameRoom();
    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);

    GameRoom result = service.getRoom(gameRoomId);

    assertEquals(gameRoom, result);
    verify(gameRoomRepository).findByGameRoomId(gameRoomId);
  }

  @Test
  public void shouldCreateTicTacToeGameRoom() {

    String gameRoomName = "Room 1";
    GameRoom gameRoom = new GameRoom();
    Game game = new Game();
    when(gameService.createGame()).thenReturn(game);
    when(gameRoomRepository.save(any(GameRoom.class))).thenReturn(gameRoom);

    GameRoom result = service.createRoom(gameRoomName);

    assertEquals(gameRoomName, result.getGameRoomName());
    assertEquals(GameTitle.DOTSANDBOXES.name(), result.getGameTitle());
    assertEquals(game, result.getGame());
    assertTrue(result.isActive());
    assertEquals("X", result.getFirstUserSymbol());
    assertEquals("O", result.getSecondUserSymbol());
    verify(gameService).createGame();
    verify(gameRoomRepository).save(any(GameRoom.class));
  }

  @Test
  public void shouldDeleteGameRoom() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);

    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    service.deleteRoom(gameRoomId);

    // The old JPA cascade deleted the whole game graph with the room; the
    // graph query deletes it explicitly instead of orphaning the board.
    verify(gameRepository).deleteGameGraph(GAME_ID);
    verify(gameRoomRepository, never()).deleteById(anyString());
  }

  @Test
  public void shouldDeleteGameRoomWithoutAGame() {

    String gameRoomId = "room1";

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);

    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    service.deleteRoom(gameRoomId);

    verify(gameRoomRepository).deleteById(gameRoomId);
    verify(gameRepository, never()).deleteGameGraph(anyString());
  }

  @Test
  public void shouldJoinGameRoomPlayerNotJoined() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(null);
    gameRoom.setSecondUser(null);
    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));
    // The claim is the write: it seats the player and bumps the version.
    when(gameRoomRepository.joinRoomClaim(gameRoomId, 0L, FIRST_USER_ID))
        .thenAnswer(invocation -> {
          gameRoom.setFirstUser(FIRST_USER_ID);
          gameRoom.setVersion(1L);
          return Optional.of(gameRoom);
        });

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);

    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    authenticateAs(FIRST_USER);
    service.joinRoom(roomPlayerDto);

    verify(gameRoomRepository).joinRoomClaim(gameRoomId, 0L, FIRST_USER_ID);
    verify(userServiceClient).findById(FIRST_USER_ID);

    assertEquals(FIRST_USER_ID, gameRoom.getFirstUser());
    assertNull(gameRoom.getSecondUser());
    assertEquals(Set.of(FIRST_USER_ID), playerIds(game));
    verify(gameRepository).save(game);
    // The claim persists the slot; no separate room save is needed.
    verify(gameRoomRepository, never()).save(any(GameRoom.class));
  }

  @Test
  public void shouldJoinGameRoomSecondPlayerAndStartTheTurn() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    Set<Player> players = new HashSet<>();
    players.add(new Player(FIRST_USER_ID));
    game.setPlayers(players);

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(null);
    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));
    when(gameRoomRepository.joinRoomClaim(gameRoomId, 0L, SECOND_USER_ID))
        .thenAnswer(invocation -> {
          gameRoom.setSecondUser(SECOND_USER_ID);
          gameRoom.setCurrentTurnUserId(FIRST_USER_ID);
          gameRoom.setVersion(1L);
          return Optional.of(gameRoom);
        });

    User secondUser = new User(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD);
    secondUser.setUserId(SECOND_USER_ID);

    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(SECOND_USER_ID);

    authenticateAs(SECOND_USER);
    service.joinRoom(roomPlayerDto);

    assertEquals(SECOND_USER_ID, gameRoom.getSecondUser());
    // P1 fix: the first player starts once the room is full.
    assertEquals(FIRST_USER_ID, gameRoom.getCurrentTurnUserId());
    assertEquals(Set.of(FIRST_USER_ID, SECOND_USER_ID), playerIds(game));
    verify(gameRepository).save(game);
    verify(gameRoomRepository, never()).save(any(GameRoom.class));
  }

  @Test
  public void shouldRetryJoinAfterLosingTheClaimToASimultaneousJoin() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    Set<Player> players = new HashSet<>();
    players.add(new Player(FIRST_USER_ID));
    game.setPlayers(players);

    GameRoom emptyRoom = new GameRoom();
    emptyRoom.setGame(game);
    emptyRoom.setGameRoomId(gameRoomId);
    emptyRoom.setFirstUser(null);
    emptyRoom.setSecondUser(null);

    GameRoom seatedRoom = new GameRoom();
    seatedRoom.setGame(game);
    seatedRoom.setGameRoomId(gameRoomId);
    seatedRoom.setFirstUser(FIRST_USER_ID);
    seatedRoom.setVersion(1L);

    when(gameRoomRepository.findById(gameRoomId))
        .thenReturn(Optional.of(emptyRoom), Optional.of(seatedRoom), Optional.of(seatedRoom));
    // The first claim loses to a simultaneous join; the retry seats the
    // second player against the bumped version.
    when(gameRoomRepository.joinRoomClaim(gameRoomId, 0L, SECOND_USER_ID))
        .thenReturn(Optional.empty());
    when(gameRoomRepository.joinRoomClaim(gameRoomId, 1L, SECOND_USER_ID))
        .thenAnswer(invocation -> {
          seatedRoom.setSecondUser(SECOND_USER_ID);
          seatedRoom.setCurrentTurnUserId(FIRST_USER_ID);
          seatedRoom.setVersion(2L);
          return Optional.of(seatedRoom);
        });

    User secondUser = new User(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD);
    secondUser.setUserId(SECOND_USER_ID);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(SECOND_USER_ID);

    authenticateAs(SECOND_USER);
    service.joinRoom(roomPlayerDto);

    assertEquals(SECOND_USER_ID, seatedRoom.getSecondUser());
    assertEquals(Set.of(FIRST_USER_ID, SECOND_USER_ID), playerIds(game));
    verify(gameRoomRepository).joinRoomClaim(gameRoomId, 0L, SECOND_USER_ID);
    verify(gameRoomRepository).joinRoomClaim(gameRoomId, 1L, SECOND_USER_ID);
  }

  @Test
  public void shouldJoinGameRoomAlreadyMemberChangesNothing() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    Set<Player> players = new HashSet<>();
    players.add(new Player(FIRST_USER_ID));
    game.setPlayers(players);

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(null);
    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);

    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    authenticateAs(FIRST_USER);
    service.joinRoom(roomPlayerDto);

    assertNull(gameRoom.getSecondUser());
    assertEquals(Set.of(FIRST_USER_ID), playerIds(game));
    verify(gameRepository, never()).save(any(Game.class));
    // A re-join of an existing member changes nothing, so no claim is made.
    verify(gameRoomRepository, never()).joinRoomClaim(anyString(), anyLong(), anyString());
    verify(gameRoomRepository, never()).save(any(GameRoom.class));
  }

  @Test
  public void shouldRejectThirdUserWithoutAddingPlayer() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    Set<Player> players = new HashSet<>();
    players.add(new Player(FIRST_USER_ID));
    players.add(new Player(SECOND_USER_ID));
    game.setPlayers(players);

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    User thirdUser = new User("thirdUser", "third@example.com", "password");
    thirdUser.setUserId("third-user-id");
    when(userServiceClient.findById("third-user-id")).thenReturn(thirdUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId("third-user-id");

    authenticateAs("thirdUser");
    service.joinRoom(roomPlayerDto);

    assertEquals(Set.of(FIRST_USER_ID, SECOND_USER_ID), playerIds(game));
    verify(gameRepository, never()).save(any(Game.class));
    // A third player never changes the slots: no claim is attempted.
    verify(gameRoomRepository, never()).joinRoomClaim(anyString(), anyLong(), anyString());
    verify(gameRoomRepository, never()).save(any(GameRoom.class));
  }

  @Test
  public void shouldRejectJoinWhenPrincipalIsAnotherUser() {

    String gameRoomId = "room1";
    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    authenticateAs(SECOND_USER);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> service.joinRoom(roomPlayerDto));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
  }

  @Test
  public void shouldRejectJoinWhenUnauthenticated() {

    String gameRoomId = "room1";
    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> service.joinRoom(roomPlayerDto));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  @Test
  public void shouldLeaveGameRoomFirstUserLeaves() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId(GAME_ID);
    Set<Player> players = new HashSet<>();
    players.add(new Player(FIRST_USER_ID));
    game.setPlayers(players);

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);

    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);

    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    authenticateAs(FIRST_USER);
    service.leaveRoom(roomPlayerDto);

    verify(gameRoomRepository).findById(gameRoomId);
    verify(userServiceClient).findById(FIRST_USER_ID);

    assertNull(gameRoom.getFirstUser());
    assertTrue(game.getPlayers().isEmpty());
    // The leaver was on turn: the turn is handed to the remaining player.
    assertEquals(SECOND_USER_ID, gameRoom.getCurrentTurnUserId());
    verify(gameRepository).save(game);
    // SDN's saves never delete a relationship removed from its collection — the
    // membership is deleted explicitly.
    verify(gameRepository).deleteMembership(GAME_ID, FIRST_USER_ID);
    // Neo4j has no dirty checking: the freed slot and the turn are persisted explicitly.
    verify(gameRoomRepository).save(gameRoom);
  }

  @Test
  public void shouldRejectLeaveWhenPrincipalIsAnotherUser() {

    String gameRoomId = "room1";
    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);
    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    authenticateAs(SECOND_USER);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> service.leaveRoom(roomPlayerDto));

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    // A rejected leave must not free the slot or persist anything.
    assertEquals(FIRST_USER_ID, gameRoom.getFirstUser());
    verify(gameRoomRepository, never()).save(any());
    verify(gameRepository, never()).save(any());
  }

  @Test
  public void shouldRejectLeaveWhenUnauthenticated() {

    String gameRoomId = "room1";
    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom gameRoom = new GameRoom();
    gameRoom.setGame(game);
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);
    when(gameRoomRepository.findById(gameRoomId)).thenReturn(Optional.of(gameRoom));

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(gameRoomId);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    org.springframework.web.server.ResponseStatusException exception =
        assertThrows(
            org.springframework.web.server.ResponseStatusException.class,
            () -> service.leaveRoom(roomPlayerDto));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    assertEquals(FIRST_USER_ID, gameRoom.getFirstUser());
    verify(gameRoomRepository, never()).save(any());
    verify(gameRepository, never()).save(any());
  }

  private Set<String> playerIds(Game game) {

    return game.getPlayers().stream().map(Player::getUserId).collect(Collectors.toSet());
  }

  @Test
  void testMarkReadyPersistsReadinessThroughTheVersionClaimAndTransitionsToReady() {

    GameRoom room = new GameRoom();
    room.setGameRoomId("room-1");
    room.setFirstUser(FIRST_USER_ID);
    room.setSecondUser(SECOND_USER_ID);
    room.setRoomState(com.platform.common.room.RoomState.WAITING);
    room.setFirstUserReady(true);
    room.setVersion(3L);
    when(gameRoomRepository.findById("room-1")).thenReturn(Optional.of(room));

    GameRoom claimed = new GameRoom();
    claimed.setGameRoomId("room-1");
    claimed.setFirstUser(FIRST_USER_ID);
    claimed.setSecondUser(SECOND_USER_ID);
    claimed.setFirstUserReady(true);
    claimed.setSecondUserReady(true);
    claimed.setRoomState(com.platform.common.room.RoomState.WAITING);
    claimed.setVersion(4L);
    when(gameRoomRepository.markReadyClaim("room-1", 3L, SECOND_USER_ID))
        .thenReturn(Optional.of(claimed));
    when(gameRoomRepository.findById("room-1")).thenReturn(Optional.of(room), Optional.of(claimed));

    service.markReady("room-1", SECOND_USER_ID);

    verify(gameRoomRepository).markReadyClaim("room-1", 3L, SECOND_USER_ID);
    verify(gameRoomRepository).transitionRoomState("room-1", 4L, "WAITING", "READY", true);
  }

  @Test
  void testMarkReadyRejectsTerminalRooms() {

    GameRoom room = new GameRoom();
    room.setGameRoomId("room-1");
    room.setFirstUser(FIRST_USER_ID);
    room.setRoomState(com.platform.common.room.RoomState.FINISHED);
    when(gameRoomRepository.findById("room-1")).thenReturn(Optional.of(room));

    assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> service.markReady("room-1", FIRST_USER_ID));
  }
}
