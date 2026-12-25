package com.platform.dotsandboxes.service.multiplayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.client.UserServiceClient;
import com.platform.dotsandboxes.dto.DotsAndBoxesDto;
import com.platform.dotsandboxes.dto.DotsAndBoxesResultDto;
import com.platform.dotsandboxes.dto.User;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;
import com.platform.dotsandboxes.model.ProcessedMove;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import com.platform.dotsandboxes.repository.processedmove.ProcessedMoveRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class DotsAndBoxesMultiplayerServiceImplTest {

  private static final String FIRST_USER_ID = "firstUserId";
  private static final String FIRST_USER = "firstUser";
  private static final String FIRST_USER_EMAIL = "firstUserEmail";
  private static final String FIRST_USER_PASSWORD = "firstUserPassword";

  private static final String SECOND_USER_ID = "secondUserId";
  private static final String SECOND_USER = "secondUser";
  private static final String SECOND_USER_EMAIL = "secondUserEmail";
  private static final String SECOND_USER_PASSWORD = "secondUserPassword";

  @Mock private DotsAndBoxesGameRoomRepository gameRoomRepository;

  @Mock private BoxRepository boxRepository;

  @Mock private EdgeRepository edgeRepository;

  @Mock private UserServiceClient userServiceClient;

  @Mock private ProcessedMoveRepository processedMoveRepository;

  @InjectMocks private DotsAndBoxesMultiplayerServiceImpl service;

  @BeforeEach
  public void setup() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  public void testCheckGame_AllBoxesUsed_FirstUserWins() {

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);

    User secondUser = new User(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD);
    secondUser.setUserId(SECOND_USER_ID);

    String gameRoomId = "room1";
    // P1 fix: was "user1" - a NON-MEMBER sender; the membership guard rejects
    // it. The mover must be the first player (who starts the game).
    String senderId = FIRST_USER_ID;
    String edgePosition = "A1-A2";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    Dot dotA1 = new Dot();
    dotA1.setXAxis("A");
    dotA1.setYAxis("1");

    Dot dotA2 = new Dot();
    dotA2.setXAxis("A");
    dotA2.setYAxis("2");

    List<Edge> edges = new ArrayList<>();

    Box box1 = new Box();
    box1.setBoxId("box-1");
    box1.setBoxName("A1A2B1B2");
    box1.setOrderBox(1);
    box1.setBoxAvailable(true);

    Edge edge1 = new Edge();
    edge1.setBox(box1);
    edge1.setEdgeAvailable(true);
    edge1.setFromDot(dotA1);
    edge1.setToDot(dotA2);
    edge1.setOrderEdge(1);

    Edge edge2 = new Edge();
    edge2.setBox(box1);
    edge2.setEdgeAvailable(true);
    edge2.setFromDot(dotA1);
    edge2.setToDot(dotA2);
    edge2.setOrderEdge(3);

    edges.add(edge1);
    edges.add(edge2);

    List<Box> boxes = new ArrayList<>();
    boxes.add(box1);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));
    when(edgeRepository.findAllByGameId(game.getId())).thenReturn(edges);
    when(boxRepository.findByGameId(game.getId())).thenReturn(boxes);
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(senderId);
    message.setMessage(edgePosition);

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    // P1 fix: was verify(edge1)/verify(gameBox1) - Mockito verify() on REAL
    // objects (not mocks) always throws NotAMockException. Assert state instead.
    assertFalse(edge1.isEdgeAvailable());
    assertFalse(box1.isBoxAvailable());
    assertEquals(FIRST_USER_ID, box1.getUserId());

    assertEquals(FIRST_USER_ID, resultDto.getWinnerId());
    assertEquals(SECOND_USER_ID, resultDto.getLoserId());
    assertFalse(resultDto.isDraw());
    // P1 fix: completing a box keeps the turn with the mover (extra-turn rule).
    assertEquals(FIRST_USER_ID, gameRoom.getCurrentTurnUserId());

    // Neo4j has no dirty checking: the move persists explicitly — the room
    // first (its cascade still mirrors the stored state), then the edges and
    // the claimed boxes last.
    verify(gameRoomRepository).save(gameRoom);
    verify(edgeRepository).saveAll(List.of(edge1, edge2));
    verify(boxRepository).saveAll(List.of(box1));
  }

  @Test
  public void testCheckGame_SharedEdgeCompletesTwoBoxesAndKeepsTurn() {

    User firstUser = new User(FIRST_USER, FIRST_USER_EMAIL, FIRST_USER_PASSWORD);
    firstUser.setUserId(FIRST_USER_ID);

    User secondUser = new User(SECOND_USER, SECOND_USER_EMAIL, SECOND_USER_PASSWORD);
    secondUser.setUserId(SECOND_USER_ID);

    String gameRoomId = "room-double-box";
    String senderId = FIRST_USER_ID;
    // The shared edge between the two boxes: each box owns a copy of it.
    String edgePosition = "A2-B2";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);

    Dot dotA2 = new Dot();
    dotA2.setXAxis("A");
    dotA2.setYAxis("2");

    Dot dotB2 = new Dot();
    dotB2.setXAxis("B");
    dotB2.setYAxis("2");

    Box box1 = new Box();
    box1.setBoxId("box-1");
    box1.setBoxName("A1A2B1B2");
    box1.setOrderBox(1);
    box1.setBoxAvailable(true);

    Box box2 = new Box();
    box2.setBoxId("box-2");
    box2.setBoxName("A2A3B2B3");
    box2.setOrderBox(2);
    box2.setBoxAvailable(true);

    // Shared edge copies: still available (the move under test). orderEdge 3
    // (left) for both boxes, as mapEdges expects one edge per order 1..4.
    Edge shared1 = new Edge();
    shared1.setBox(box1);
    shared1.setEdgeAvailable(true);
    shared1.setFromDot(dotA2);
    shared1.setToDot(dotB2);
    shared1.setOrderEdge(3);

    Edge shared2 = new Edge();
    shared2.setBox(box2);
    shared2.setEdgeAvailable(true);
    shared2.setFromDot(dotA2);
    shared2.setToDot(dotB2);
    shared2.setOrderEdge(3);

    // Every other boundary edge of both boxes is already drawn. Distinct
    // dot pairs so drawEdges does not mistake them for the shared edge.
    List<Edge> edges = new ArrayList<>(List.of(shared1, shared2));
    String[][] fillerDots = {{"A", "1", "B", "1"}, {"A", "1", "A", "2"}, {"B", "1", "B", "2"}};
    int[] fillerOrders = {1, 2, 4};
    for (Box box : List.of(box1, box2)) {
      for (int i = 0; i < fillerDots.length; i++) {
        Dot from = new Dot();
        from.setXAxis(fillerDots[i][0]);
        from.setYAxis(fillerDots[i][1]);
        Dot to = new Dot();
        to.setXAxis(fillerDots[i][2]);
        to.setYAxis(fillerDots[i][3]);
        Edge drawn = new Edge();
        drawn.setBox(box);
        drawn.setEdgeAvailable(false);
        drawn.setFromDot(from);
        drawn.setToDot(to);
        drawn.setOrderEdge(fillerOrders[i]);
        edges.add(drawn);
      }
    }

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));
    when(edgeRepository.findAllByGameId(game.getId())).thenReturn(edges);
    when(boxRepository.findByGameId(game.getId())).thenReturn(List.of(box1, box2));
    when(userServiceClient.findById(FIRST_USER_ID)).thenReturn(firstUser);
    when(userServiceClient.findById(SECOND_USER_ID)).thenReturn(secondUser);

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(senderId);
    message.setMessage(edgePosition);

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    // Both boxes claimed by the mover, both shared-edge copies drawn.
    assertFalse(box1.isBoxAvailable());
    assertFalse(box2.isBoxAvailable());
    assertEquals(FIRST_USER_ID, box1.getUserId());
    assertEquals(FIRST_USER_ID, box2.getUserId());
    assertFalse(shared1.isEdgeAvailable());
    assertFalse(shared2.isEdgeAvailable());
    // Completing boxes keeps the turn with the mover (extra-turn rule).
    assertEquals(FIRST_USER_ID, gameRoom.getCurrentTurnUserId());
    verify(boxRepository).saveAll(List.of(box1, box2));
  }

  @Test
  public void testCheckGame_OutOfTurnMoveRejected() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID); // first player is on turn

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(SECOND_USER_ID); // not on turn
    message.setMessage("A1-A2");

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertTrue(resultDto.isTryAgain());
    assertNull(resultDto.getGameDetails()); // nothing applied

    // A rejected move persists nothing at all.
    verify(gameRoomRepository, never()).save(any(GameRoom.class));
    verify(edgeRepository, never()).saveAll(any());
    verify(boxRepository, never()).saveAll(any());
  }

  @Test
  public void testCheckGame_NormalMovePassesTurn() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);

    Dot a1 = new Dot();
    a1.setXAxis("A");
    a1.setYAxis("1");

    Dot b1 = new Dot();
    b1.setXAxis("B");
    b1.setYAxis("1");

    Dot a2 = new Dot();
    a2.setXAxis("A");
    a2.setYAxis("2");

    Dot b2 = new Dot();
    b2.setXAxis("B");
    b2.setYAxis("2");

    Box box = new Box();
    box.setBoxId("box-1");
    box.setBoxName("A1B1A2B2"); // seed convention: TL, TR, BL, BR
    box.setOrderBox(1);
    box.setBoxAvailable(true);

    List<Edge> edges = new ArrayList<>();

    Edge top = new Edge();
    top.setBox(box);
    top.setEdgeAvailable(true);
    top.setFromDot(a1);
    top.setToDot(b1);
    top.setOrderEdge(1);

    Edge left = new Edge();
    left.setBox(box);
    left.setEdgeAvailable(true);
    left.setFromDot(a1);
    left.setToDot(a2);
    left.setOrderEdge(3);

    Edge right = new Edge();
    right.setBox(box);
    right.setEdgeAvailable(true);
    right.setFromDot(b1);
    right.setToDot(b2);
    right.setOrderEdge(4);

    Edge bottom = new Edge();
    bottom.setBox(box);
    bottom.setEdgeAvailable(true);
    bottom.setFromDot(a2);
    bottom.setToDot(b2);
    bottom.setOrderEdge(2);

    edges.add(top);
    edges.add(left);
    edges.add(right);
    edges.add(bottom);

    List<Box> boxes = new ArrayList<>();
    boxes.add(box);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));
    when(edgeRepository.findAllByGameId(game.getId())).thenReturn(edges);
    when(boxRepository.findByGameId(game.getId())).thenReturn(boxes);

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A1-B1"); // top edge - does NOT complete the box

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertFalse(resultDto.isTryAgain());
    assertFalse(top.isEdgeAvailable()); // move applied
    assertTrue(box.isBoxAvailable()); // box NOT completed
    assertEquals(SECOND_USER_ID, gameRoom.getCurrentTurnUserId()); // turn passed

    // Neo4j has no dirty checking: the move persists explicitly — only the
    // drawn edge and the room; no box was claimed.
    verify(gameRoomRepository).save(gameRoom);
    verify(edgeRepository).saveAll(List.of(top));
    verify(boxRepository).saveAll(List.of());
  }

  @Test
  public void testCheckGame_LostClaimRejectsAndPersistsNothing() {

    String gameRoomId = "room-lost-claim";
    String senderId = FIRST_USER_ID;

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    // A concurrent move already bumped the version: the claim matches nothing.
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.empty());

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(senderId);
    message.setMessage("A1-B1");

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertTrue(resultDto.isTryAgain());
    verify(gameRoomRepository, never()).save(any());
    verify(edgeRepository, never()).saveAll(any());
    verify(boxRepository, never()).saveAll(any());
  }

  @Test
  public void testCheckGame_NullRoomOrMessageRejected() {

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A1-A2");

    assertTrue(service.validateTry(null, message).isTryAgain());
    assertTrue(service.validateTry(new GameRoom(), null).isTryAgain());
    verify(gameRoomRepository, never()).findByGameRoomId(any());
  }

  @Test
  public void testCheckGame_InvalidEdgePositionsRejected() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));

    // Diagonal, out-of-bounds, malformed and trailing-character positions.
    String[] invalidPositions = {"A1-B2", "H1-H2", "A8-A9", "A1A2", "A1-A2X", "1A-2A", null};
    for (String invalidPosition : invalidPositions) {
      DotsAndBoxesDto message = new DotsAndBoxesDto();
      message.setSenderId(FIRST_USER_ID);
      message.setMessage(invalidPosition);

      DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

      assertTrue(resultDto.isTryAgain(), "expected rejection for: " + invalidPosition);
      assertNull(resultDto.getGameDetails());
    }
    verify(edgeRepository, never()).findAllByGameId(any());
  }

  @Test
  public void testCheckGame_ReverseEdgeIsCanonicalized() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);

    Dot a1 = new Dot();
    a1.setXAxis("A");
    a1.setYAxis("1");

    Dot b1 = new Dot();
    b1.setXAxis("B");
    b1.setYAxis("1");

    Dot a2 = new Dot();
    a2.setXAxis("A");
    a2.setYAxis("2");

    Dot b2 = new Dot();
    b2.setXAxis("B");
    b2.setYAxis("2");

    Box box = new Box();
    box.setBoxId("box-1");
    box.setBoxName("A1B1A2B2"); // seed convention: TL, TR, BL, BR
    box.setOrderBox(1);
    box.setBoxAvailable(true);

    Edge top = new Edge();
    top.setBox(box);
    top.setEdgeAvailable(true);
    top.setFromDot(a1);
    top.setToDot(b1);
    top.setOrderEdge(1);

    Edge left = new Edge();
    left.setBox(box);
    left.setEdgeAvailable(true);
    left.setFromDot(a1);
    left.setToDot(a2);
    left.setOrderEdge(3);

    Edge right = new Edge();
    right.setBox(box);
    right.setEdgeAvailable(true);
    right.setFromDot(b1);
    right.setToDot(b2);
    right.setOrderEdge(4);

    Edge bottom = new Edge();
    bottom.setBox(box);
    bottom.setEdgeAvailable(true);
    bottom.setFromDot(a2);
    bottom.setToDot(b2);
    bottom.setOrderEdge(2);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));
    when(edgeRepository.findAllByGameId(game.getId()))
        .thenReturn(List.of(top, left, right, bottom));
    when(boxRepository.findByGameId(game.getId())).thenReturn(List.of(box));

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A2-A1"); // reverse of the stored A1-A2 edge

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertFalse(resultDto.isTryAgain());
    assertFalse(left.isEdgeAvailable()); // move applied via canonicalization
    assertTrue(top.isEdgeAvailable());
  }

  @Test
  public void testCheckGame_InactiveRoomMoveRejected() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    // active defaults to false: a closed (terminal) room
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any())).thenReturn(Optional.of(gameRoom));

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A1-B1");

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertTrue(resultDto.isTryAgain());
    assertNull(resultDto.getGameDetails()); // nothing applied
    verify(gameRoomRepository, never()).save(any(GameRoom.class));
    verify(edgeRepository, never()).saveAll(any());
    verify(boxRepository, never()).saveAll(any());
  }

  @Test
  public void testCheckGame_DuplicateMoveIdReturnsStoredResult() throws Exception {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);
    gameRoom.setVersion(3);

    DotsAndBoxesResultDto storedDto = new DotsAndBoxesResultDto();
    storedDto.setSenderId(FIRST_USER_ID);
    storedDto.setMoveId("move-1");
    storedDto.setGameVersion(4);

    ProcessedMove stored = new ProcessedMove();
    stored.setId(gameRoomId + ":move-1");
    stored.setGameRoomId(gameRoomId);
    stored.setMoveId("move-1");
    stored.setResultJson(
        new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(storedDto));
    stored.setResultingVersion(4);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(processedMoveRepository.findByGameRoomIdAndMoveId(gameRoomId, "move-1"))
        .thenReturn(Optional.of(stored));

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A1-A2");
    message.setMoveId("move-1");
    message.setExpectedVersion(3L);

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertEquals("move-1", resultDto.getMoveId());
    assertEquals(4L, resultDto.getGameVersion());
    verify(gameRoomRepository, never()).claimMove(any(), anyLong(), any());
    verify(edgeRepository, never()).findAllByGameId(any());
  }

  @Test
  public void testCheckGame_StaleExpectedVersionRejectedWithCurrentVersion() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);
    gameRoom.setVersion(5);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(gameRoomId, 2L, FIRST_USER_ID)).thenReturn(Optional.empty());

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A1-B1");
    message.setMoveId("move-2");
    message.setExpectedVersion(2L);

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertTrue(resultDto.isTryAgain());
    assertEquals(5L, resultDto.getGameVersion()); // resync metadata
    verify(edgeRepository, never()).findAllByGameId(any());
  }

  @Test
  public void testCheckGame_AcceptedMoveStampsVersionAndPersistsResult() {

    String gameRoomId = "room1";

    Game game = new Game();
    game.setId("1L");

    GameRoom gameRoom = new GameRoom();
    gameRoom.setGameRoomId(gameRoomId);
    gameRoom.setFirstUser(FIRST_USER_ID);
    gameRoom.setSecondUser(SECOND_USER_ID);
    gameRoom.setGame(game);
    gameRoom.setActive(true);
    gameRoom.setCurrentTurnUserId(FIRST_USER_ID);
    gameRoom.setVersion(3);

    Dot dotA1 = new Dot();
    dotA1.setXAxis("A");
    dotA1.setYAxis("1");

    Dot dotB1 = new Dot();
    dotB1.setXAxis("B");
    dotB1.setYAxis("1");

    Dot dotA2 = new Dot();
    dotA2.setXAxis("A");
    dotA2.setYAxis("2");

    Dot dotB2 = new Dot();
    dotB2.setXAxis("B");
    dotB2.setYAxis("2");

    Box box = new Box();
    box.setBoxId("box-1");
    box.setBoxName("A1B1A2B2"); // seed convention: TL, TR, BL, BR
    box.setOrderBox(1);
    box.setBoxAvailable(true);

    Edge top = new Edge();
    top.setBox(box);
    top.setEdgeAvailable(true);
    top.setFromDot(dotA1);
    top.setToDot(dotB1);
    top.setOrderEdge(1);

    Edge left = new Edge();
    left.setBox(box);
    left.setEdgeAvailable(true);
    left.setFromDot(dotA1);
    left.setToDot(dotA2);
    left.setOrderEdge(3);

    Edge right = new Edge();
    right.setBox(box);
    right.setEdgeAvailable(true);
    right.setFromDot(dotB1);
    right.setToDot(dotB2);
    right.setOrderEdge(4);

    Edge bottom = new Edge();
    bottom.setBox(box);
    bottom.setEdgeAvailable(true);
    bottom.setFromDot(dotA2);
    bottom.setToDot(dotB2);
    bottom.setOrderEdge(2);

    when(gameRoomRepository.findByGameRoomId(gameRoomId)).thenReturn(gameRoom);
    when(gameRoomRepository.claimMove(any(), anyLong(), any()))
        .thenAnswer(invocation -> {
          gameRoom.setVersion(4); // the claim bumps the version
          return Optional.of(gameRoom);
        });
    when(edgeRepository.findAllByGameId(game.getId()))
        .thenReturn(List.of(top, left, right, bottom));
    when(boxRepository.findByGameId(game.getId())).thenReturn(List.of(box));

    DotsAndBoxesDto message = new DotsAndBoxesDto();
    message.setSenderId(FIRST_USER_ID);
    message.setMessage("A1-A2");
    message.setMoveId("move-3");
    message.setExpectedVersion(3L);

    DotsAndBoxesResultDto resultDto = service.validateTry(gameRoom, message);

    assertFalse(resultDto.isTryAgain());
    assertEquals(4L, resultDto.getGameVersion());
    assertEquals("move-3", resultDto.getMoveId());
    assertFalse(left.isEdgeAvailable());
    verify(processedMoveRepository).save(any(ProcessedMove.class));
  }
}
