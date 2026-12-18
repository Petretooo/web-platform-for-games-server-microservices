package dotsandboxes.service.gameroom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dotsandboxes.dto.BoxDetailsDto;
import dotsandboxes.dto.DotsAndBoxesPlayerDto;
import dotsandboxes.dto.EdgeDetailsDto;
import dotsandboxes.dto.GameDetailsDto;
import dotsandboxes.dto.User;
import dotsandboxes.model.Box;
import dotsandboxes.model.Dot;
import dotsandboxes.model.Edge;
import dotsandboxes.model.Game;
import dotsandboxes.model.GameBox;
import dotsandboxes.model.GameRoom;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.gamebox.GameBoxRepository;
import dotsandboxes.repository.gameroom.DotsAndBoxesGameRoomRepository;
import dotsandboxes.repository.gameuser.GameUserRepository;
import dotsandboxes.service.game.GameService;
import dotsandboxes.utils.UserServiceException;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Board-level tests for {@link GameRoomServiceImpl}: the full 6×6 board maps to the exact render
 * order and colors the clients expect, the room is closed with its winner recorded, and a failing
 * user service is reported as a user-service error.
 */
@ExtendWith(MockitoExtension.class)
class GameRoomServiceImplBoardTest {

  private static final String GAME_ID = "game-1";

  private static final String ROOM_ID = "room-1";

  private static final String FIRST_USER_ID = "firstUserId";

  private static final String SECOND_USER_ID = "secondUserId";

  private static final String USERNAME = "Peter";

  private static final String GAME_ROOM_NOT_FOUND_MESSAGE = "Game room not found: ";

  private static final String USER_SERVICE_ERROR_MESSAGE = "user service unreachable";

  private static final String EDGE_COLOR_FIRST_PLAYER = "red";

  private static final String EDGE_COLOR_SECOND_PLAYER = "blue";

  private static final String EDGE_COLOR_DEFAULT = "whitesmoke";

  private static final String BOX_COLOR_FIRST_PLAYER = "#e74a4a6c";

  private static final String BOX_COLOR_SECOND_PLAYER = "#4a4de76c";

  private static final String BOX_COLOR_DEFAULT = "#ffffff46";

  private static final String BOX_NAME_PREFIX = "box-";

  private static final String FROM_DOT_X_AXIS = "A";

  private static final String FROM_DOT_Y_AXIS = "1";

  private static final String TO_DOT_X_AXIS = "B";

  private static final String TO_DOT_Y_AXIS = "2";

  private static final int TOP_EDGE_ORDER = 1;

  private static final int BOTTOM_EDGE_ORDER = 2;

  private static final int LEFT_EDGE_ORDER = 3;

  private static final int RIGHT_EDGE_ORDER = 4;

  private static final int BOARD_SIZE = 6;

  private static final int FULL_BOARD_BOX_COUNT = BOARD_SIZE * BOARD_SIZE;

  private static final int EXPECTED_EDGE_DTO_COUNT = 84;

  private static final int GAME_SIZE = 7;

  @Mock private DotsAndBoxesGameRoomRepository gameRoomRepository;

  @Mock private GameBoxRepository gameBoxRepository;

  @Mock private EdgeRepository edgeRepository;

  @Mock private GameUserRepository gameUserRepository;

  @Mock private GameService gameService;

  @Mock private RestTemplate restTemplate;

  @InjectMocks private GameRoomServiceImpl service;

  @Test
  void testUpdateGameRoomClosesTheRoomAndRecordsTheWinner() {

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom room = new GameRoom();
    room.setGame(game);
    when(gameRoomRepository.findById(ROOM_ID)).thenReturn(Optional.of(room));
    when(gameService.getGame(GAME_ID)).thenReturn(game);

    service.updateGameRoom(ROOM_ID, USERNAME);

    verify(gameService).getGame(GAME_ID);
    assertFalse(room.isActive());
    assertEquals(USERNAME, game.getWinnerUsername());
  }

  @Test
  void testUpdateGameRoomWithUnknownRoomThrows() {

    when(gameRoomRepository.findById(ROOM_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.updateGameRoom(ROOM_ID, USERNAME))
        .isInstanceOf(EntityNotFoundException.class)
        .hasMessage(GAME_ROOM_NOT_FOUND_MESSAGE + ROOM_ID);
  }

  @Test
  void testGetGameDetailsMapsTheFullBoardInRenderOrder() {

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom room = new GameRoom();
    room.setGameRoomId(ROOM_ID);
    room.setGame(game);
    room.setFirstUser(FIRST_USER_ID);
    room.setSecondUser(SECOND_USER_ID);

    List<Edge> edges = new ArrayList<>();
    List<GameBox> gameBoxes = buildFullBoard(game, edges);
    when(gameBoxRepository.findAllByGameId(GAME_ID)).thenReturn(gameBoxes);
    when(edgeRepository.findAllByGameId(GAME_ID)).thenReturn(edges);

    GameDetailsDto gameDetails = service.getGameDetails(room);

    assertEquals(GAME_ID, gameDetails.getGameId());
    assertEquals(GAME_SIZE, gameDetails.getGameSize());
    assertEquals(FULL_BOARD_BOX_COUNT, gameDetails.getBoxDetails().size());
    assertEquals(EXPECTED_EDGE_DTO_COUNT, gameDetails.getEdges().size());

    List<BoxDetailsDto> boxDetails = gameDetails.getBoxDetails();
    for (int index = 0; index < boxDetails.size(); index++) {
      assertEquals(index + 1, boxDetails.get(index).getOrderBox());
    }

    List<EdgeDetailsDto> edgeDetails = gameDetails.getEdges();
    for (int index = 0; index < edgeDetails.size(); index++) {
      assertEquals(index, edgeDetails.get(index).getOrderEdge());
    }
  }

  @Test
  void testGetGameDetailsColorsEveryEdgeAfterItsOwner() {

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom room = new GameRoom();
    room.setGame(game);
    room.setFirstUser(FIRST_USER_ID);
    room.setSecondUser(SECOND_USER_ID);

    List<Edge> edges = new ArrayList<>();
    List<GameBox> gameBoxes = buildFullBoard(game, edges);
    when(gameBoxRepository.findAllByGameId(GAME_ID)).thenReturn(gameBoxes);
    when(edgeRepository.findAllByGameId(GAME_ID)).thenReturn(edges);

    GameDetailsDto gameDetails = service.getGameDetails(room);

    List<EdgeDetailsDto> firstPlayerEdges =
        gameDetails.getEdges().stream()
            .filter(edge -> FIRST_USER_ID.equals(edge.getUserId()))
            .toList();
    List<EdgeDetailsDto> secondPlayerEdges =
        gameDetails.getEdges().stream()
            .filter(edge -> SECOND_USER_ID.equals(edge.getUserId()))
            .toList();
    List<EdgeDetailsDto> unownedEdges =
        gameDetails.getEdges().stream().filter(edge -> edge.getUserId() == null).toList();

    assertThat(firstPlayerEdges).isNotEmpty();
    assertThat(firstPlayerEdges)
        .allMatch(edge -> EDGE_COLOR_FIRST_PLAYER.equals(edge.getEdgeColor()));
    assertThat(secondPlayerEdges).isNotEmpty();
    assertThat(secondPlayerEdges)
        .allMatch(edge -> EDGE_COLOR_SECOND_PLAYER.equals(edge.getEdgeColor()));
    assertThat(unownedEdges).isNotEmpty();
    assertThat(unownedEdges).allMatch(edge -> EDGE_COLOR_DEFAULT.equals(edge.getEdgeColor()));
  }

  @Test
  void testGetGameDetailsColorsEveryBoxAfterItsOwner() {

    Game game = new Game();
    game.setId(GAME_ID);
    GameRoom room = new GameRoom();
    room.setGame(game);
    room.setFirstUser(FIRST_USER_ID);
    room.setSecondUser(SECOND_USER_ID);

    List<Edge> edges = new ArrayList<>();
    List<GameBox> gameBoxes = buildFullBoard(game, edges);
    when(gameBoxRepository.findAllByGameId(GAME_ID)).thenReturn(gameBoxes);
    when(edgeRepository.findAllByGameId(GAME_ID)).thenReturn(edges);

    GameDetailsDto gameDetails = service.getGameDetails(room);

    List<BoxDetailsDto> firstPlayerBoxes =
        gameDetails.getBoxDetails().stream()
            .filter(box -> FIRST_USER_ID.equals(box.getUserId()))
            .toList();
    List<BoxDetailsDto> secondPlayerBoxes =
        gameDetails.getBoxDetails().stream()
            .filter(box -> SECOND_USER_ID.equals(box.getUserId()))
            .toList();
    List<BoxDetailsDto> unownedBoxes =
        gameDetails.getBoxDetails().stream().filter(box -> box.getUserId() == null).toList();

    assertThat(firstPlayerBoxes).isNotEmpty();
    assertThat(firstPlayerBoxes).allMatch(box -> BOX_COLOR_FIRST_PLAYER.equals(box.getBoxColor()));
    assertThat(secondPlayerBoxes).isNotEmpty();
    assertThat(secondPlayerBoxes)
        .allMatch(box -> BOX_COLOR_SECOND_PLAYER.equals(box.getBoxColor()));
    assertThat(unownedBoxes).isNotEmpty();
    assertThat(unownedBoxes).allMatch(box -> BOX_COLOR_DEFAULT.equals(box.getBoxColor()));
  }

  @Test
  void testJoinGameRoomWithFailingUserServiceThrowsUserServiceException() {

    DotsAndBoxesPlayerDto roomPlayerDto = new DotsAndBoxesPlayerDto();
    roomPlayerDto.setGameRoomId(ROOM_ID);
    roomPlayerDto.setUserId(FIRST_USER_ID);

    GameRoom room = new GameRoom();
    when(gameRoomRepository.findByGameRoomId(ROOM_ID)).thenReturn(room);
    when(restTemplate.getForObject(anyString(), eq(User.class), eq(FIRST_USER_ID)))
        .thenThrow(new RestClientException(USER_SERVICE_ERROR_MESSAGE));

    assertThatThrownBy(() -> service.joinGameRoom(roomPlayerDto))
        .isInstanceOf(UserServiceException.class)
        .hasMessage(USER_SERVICE_ERROR_MESSAGE);
  }

  /**
   * Builds the full 6×6 board: every box carries its four edges in the render orders, and the box
   * and edge ownership cycles through the first player, the second player and unowned so every
   * color branch is exercised.
   *
   * @param game the game the board belongs to
   * @param edgesOut the list the created edge rows are collected into
   * @return the 36 box join rows of the board
   */
  private List<GameBox> buildFullBoard(Game game, List<Edge> edgesOut) {

    List<GameBox> gameBoxes = new ArrayList<>();

    Dot fromDot = new Dot();
    fromDot.setXAxis(FROM_DOT_X_AXIS);
    fromDot.setYAxis(FROM_DOT_Y_AXIS);
    Dot toDot = new Dot();
    toDot.setXAxis(TO_DOT_X_AXIS);
    toDot.setYAxis(TO_DOT_Y_AXIS);

    int[] edgeOrders = {TOP_EDGE_ORDER, BOTTOM_EDGE_ORDER, LEFT_EDGE_ORDER, RIGHT_EDGE_ORDER};

    for (int orderBox = 1; orderBox <= FULL_BOARD_BOX_COUNT; orderBox++) {

      Box box = new Box();
      box.setBoxName(BOX_NAME_PREFIX + orderBox);
      box.setOrderBox(orderBox);

      List<Edge> boxEdges = new ArrayList<>();
      for (int order : edgeOrders) {
        Edge edge = new Edge();
        edge.setBox(box);
        edge.setGameId(game.getId());
        edge.setOrderEdge(order);
        edge.setEdgeAvailable(true);
        edge.setFromDot(fromDot);
        edge.setToDot(toDot);
        edge.setUserId(ownerIdFor(orderBox));
        boxEdges.add(edge);
        edgesOut.add(edge);
      }
      box.setEdges(boxEdges);

      GameBox gameBox = new GameBox();
      gameBox.setBox(box);
      gameBox.setGame(game);
      gameBox.setBoxAvailable(false);
      gameBox.setUserId(ownerIdFor(orderBox));
      gameBoxes.add(gameBox);
    }

    return gameBoxes;
  }

  /**
   * Picks the owner of the box and its edges at the given board position, cycling through the two
   * players and the unowned state.
   *
   * @param orderBox the render position of the box on the board
   * @return the id of the owner, null while unowned
   */
  private String ownerIdFor(int orderBox) {

    if (orderBox % 3 == 1) {
      return FIRST_USER_ID;
    }
    if (orderBox % 3 == 2) {
      return SECOND_USER_ID;
    }
    return null;
  }
}
