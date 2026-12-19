package dotsandboxes.service.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dotsandboxes.model.Box;
import dotsandboxes.model.Dot;
import dotsandboxes.model.Edge;
import dotsandboxes.model.Game;
import dotsandboxes.repository.box.BoxRepository;
import dotsandboxes.repository.dot.DotRepository;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

public class GameServiceImplTest {

  private static final int BOARD_SIZE = 6;

  private static final int FULL_BOARD_BOX_COUNT = BOARD_SIZE * BOARD_SIZE;

  private static final int EDGES_PER_BOX = 4;

  @Mock private BoxRepository boxRepository;

  @Mock private EdgeRepository edgeRepository;

  @Mock private DotRepository dotRepository;

  @Mock private DotsAndBoxesGameRepository gameRepository;

  @InjectMocks private GameServiceImpl gameService;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
  }

  @Test
  public void shouldCreateGame() {

    Game game = new Game();

    when(gameRepository.save(any(Game.class))).thenReturn(game);
    when(boxRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    when(edgeRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    when(dotRepository.findAll()).thenReturn(fullBoardDots());

    Game result = gameService.createGame();

    assertNotNull(result);
    assertNotNull(result.getId());
    assertEquals(FULL_BOARD_BOX_COUNT, result.getBoxes().size());

    ArgumentCaptor<List<Box>> boxCaptor = listCaptor();
    verify(boxRepository).saveAll(boxCaptor.capture());

    List<Box> boxes = boxCaptor.getValue();
    assertEquals(FULL_BOARD_BOX_COUNT, boxes.size());

    Box firstBox = boxes.get(0);
    assertEquals("A1B1A2B2", firstBox.getBoxName());
    assertEquals(1, firstBox.getOrderBox());
    assertTrue(firstBox.isBoxAvailable());
    assertNull(firstBox.getUserId());

    Box lastBox = boxes.get(FULL_BOARD_BOX_COUNT - 1);
    assertEquals("F6G6F7G7", lastBox.getBoxName());
    assertEquals(FULL_BOARD_BOX_COUNT, lastBox.getOrderBox());

    ArgumentCaptor<List<Edge>> edgeCaptor = listCaptor();
    verify(edgeRepository).saveAll(edgeCaptor.capture());

    List<Edge> edges = edgeCaptor.getValue();
    assertEquals(FULL_BOARD_BOX_COUNT * EDGES_PER_BOX, edges.size());

    Set<String> dotCoordinates =
        fullBoardDots().stream().map(this::dotCoordinate).collect(Collectors.toSet());
    for (Edge edge : edges) {
      assertNotNull(edge.getBox());
      assertTrue(dotCoordinates.contains(dotCoordinate(edge.getFromDot())));
      assertTrue(dotCoordinates.contains(dotCoordinate(edge.getToDot())));
      assertTrue(edge.isEdgeAvailable());
      assertNull(edge.getUserId());
    }

    List<Edge> firstBoxEdges =
        edges.stream().filter(edge -> edge.getBox().getBoxName().equals("A1B1A2B2")).toList();
    assertEquals(EDGES_PER_BOX, firstBoxEdges.size());
    assertEdge(firstBoxEdges, "A", "1", "B", "1", 1);
    assertEdge(firstBoxEdges, "A", "2", "B", "2", 2);
    assertEdge(firstBoxEdges, "A", "1", "A", "2", 3);
    assertEdge(firstBoxEdges, "B", "1", "B", "2", 4);
  }

  @Test
  public void shouldGetGame() {

    String gameId = "gameId";
    Game game = new Game();
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    Game result = gameService.getGame(gameId);

    verify(gameRepository).findById(gameId);
    assertEquals(game, result);
  }

  @Test
  public void shouldDeleteGame() {

    String gameId = "gameId";

    gameService.deleteGame(gameId);

    verify(gameRepository).deleteGameGraph(gameId);
  }

  @Test
  public void shouldUpdateGameWinner() {

    String gameId = "gameId";
    String username = "winner";

    Game game = new Game();
    when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));

    gameService.updateGameWinner(gameId, username);

    verify(gameRepository).findById(gameId);
    assertEquals(username, game.getWinnerUsername());
  }

  @Test
  public void shouldGetAllGames() {

    List<Game> games = new ArrayList<>();
    games.add(new Game());
    games.add(new Game());
    when(gameRepository.findAll()).thenReturn(games);

    List<Game> result = gameService.getAllGames();

    verify(gameRepository).findAll();
    assertEquals(games, result);
  }

  /**
   * Builds the 7×7 dot grid the board materialiser wires the edges to.
   *
   * @return every dot of the board
   */
  private List<Dot> fullBoardDots() {

    List<Dot> dots = new ArrayList<>();

    for (char letter = 'A'; letter <= 'G'; letter++) {
      for (int number = 1; number <= 7; number++) {
        Dot dot = new Dot();
        dot.setXAxis(String.valueOf(letter));
        dot.setYAxis(String.valueOf(number));
        dots.add(dot);
      }
    }

    return dots;
  }

  /**
   * Reads the wire coordinate ("A1" shape) of a dot.
   *
   * @param dot the dot to read
   * @return the letter and number of the dot
   */
  private String dotCoordinate(Dot dot) {

    return dot.getXAxis() + dot.getYAxis();
  }

  /**
   * Asserts one edge of the captured edges runs between the given dots in the given render order.
   *
   * @param edges the edges of one box
   * @param fromXAxis the letter of the from-dot
   * @param fromYAxis the number of the from-dot
   * @param toXAxis the letter of the to-dot
   * @param toYAxis the number of the to-dot
   * @param order the expected render order of the edge
   */
  private void assertEdge(
      List<Edge> edges,
      String fromXAxis,
      String fromYAxis,
      String toXAxis,
      String toYAxis,
      int order) {

    boolean found =
        edges.stream()
            .anyMatch(
                edge ->
                    edge.getFromDot().getXAxis().equals(fromXAxis)
                        && edge.getFromDot().getYAxis().equals(fromYAxis)
                        && edge.getToDot().getXAxis().equals(toXAxis)
                        && edge.getToDot().getYAxis().equals(toYAxis)
                        && edge.getOrderEdge() == order);

    assertTrue(found, "missing edge " + fromXAxis + fromYAxis + "-" + toXAxis + toYAxis);
  }

  /**
   * Builds a captor for a captured list argument.
   *
   * @param <T> the element type of the list
   * @return the captor
   */
  @SuppressWarnings("unchecked")
  private <T> ArgumentCaptor<List<T>> listCaptor() {

    return ArgumentCaptor.forClass(List.class);
  }
}
