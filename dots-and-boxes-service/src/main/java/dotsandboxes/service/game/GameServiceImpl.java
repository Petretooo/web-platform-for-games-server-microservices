package dotsandboxes.service.game;

import dotsandboxes.model.Box;
import dotsandboxes.model.Dot;
import dotsandboxes.model.Edge;
import dotsandboxes.model.Game;
import dotsandboxes.repository.box.BoxRepository;
import dotsandboxes.repository.dot.DotRepository;
import dotsandboxes.repository.edge.EdgeRepository;
import dotsandboxes.repository.game.DotsAndBoxesGameRepository;
import jakarta.persistence.EntityNotFoundException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The persistence operations on the dots-and-boxes games. Creating a game materialises the whole
 * board as a graph: one box node per board box hanging off the game, and four edge nodes per box
 * wired to the seeded dots of the board.
 */
@Service
@Transactional
public class GameServiceImpl implements GameService {

  /**
   * The message of the error raised for an unknown game id.
   */
  private static final String GAME_NOT_FOUND_MESSAGE = "Game not found: ";

  /**
   * The render order of the top edge of a box.
   */
  private static final int TOP_EDGE_ORDER = 1;

  /**
   * The render order of the bottom edge of a box.
   */
  private static final int BOTTOM_EDGE_ORDER = 2;

  /**
   * The render order of the left edge of a box.
   */
  private static final int LEFT_EDGE_ORDER = 3;

  /**
   * The render order of the right edge of a box.
   */
  private static final int RIGHT_EDGE_ORDER = 4;

  /**
   * The number of boxes per board row and column.
   */
  private static final int BOARD_SIZE = 6;

  /**
   * The first column letter of the board.
   */
  private static final char FIRST_COLUMN_LETTER = 'A';

  /**
   * The index of the first letter of a dot coordinate inside a box name.
   */
  private static final int FIRST_DOT_LETTER_INDEX = 0;

  /**
   * The index of the first number of a dot coordinate inside a box name.
   */
  private static final int FIRST_DOT_NUMBER_INDEX = 1;

  /**
   * The index of the second letter of a dot coordinate inside a box name.
   */
  private static final int SECOND_DOT_LETTER_INDEX = 2;

  /**
   * The index of the second number of a dot coordinate inside a box name.
   */
  private static final int SECOND_DOT_NUMBER_INDEX = 3;

  /**
   * The index of the third letter of a dot coordinate inside a box name.
   */
  private static final int THIRD_DOT_LETTER_INDEX = 4;

  /**
   * The index of the third number of a dot coordinate inside a box name.
   */
  private static final int THIRD_DOT_NUMBER_INDEX = 5;

  /**
   * The index of the fourth letter of a dot coordinate inside a box name.
   */
  private static final int FOURTH_DOT_LETTER_INDEX = 6;

  /**
   * The index of the fourth number of a dot coordinate inside a box name.
   */
  private static final int FOURTH_DOT_NUMBER_INDEX = 7;

  /**
   * The repository persisting the boxes of the boards.
   */
  private final BoxRepository boxRepository;

  /**
   * The repository persisting the edges of the boards.
   */
  private final EdgeRepository edgeRepository;

  /**
   * The repository persisting the dots of the board.
   */
  private final DotRepository dotRepository;

  /**
   * The repository persisting the games.
   */
  private final DotsAndBoxesGameRepository gameRepository;

  /**
   * Constructs the game service over the board repositories.
   *
   * @param boxRepository the repository persisting the boxes of the boards
   * @param edgeRepository the repository persisting the edges of the boards
   * @param dotRepository the repository persisting the dots of the board
   * @param gameRepository the repository persisting the games
   */
  public GameServiceImpl(
      BoxRepository boxRepository,
      EdgeRepository edgeRepository,
      DotRepository dotRepository,
      DotsAndBoxesGameRepository gameRepository) {

    this.boxRepository = boxRepository;
    this.edgeRepository = edgeRepository;
    this.dotRepository = dotRepository;
    this.gameRepository = gameRepository;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Game createGame() {

    Game game = saveGame();

    List<Box> boxes = createBoxes(game);

    createEdges(boxes);

    return game;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Game getGame(String id) {

    return this.gameRepository
        .findById(id)
        .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + id));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void deleteGame(String id) {

    this.gameRepository.deleteGameGraph(id);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void updateGameWinner(String id, String username) {

    Game game =
        this.gameRepository
            .findById(id)
            .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + id));
    game.setWinnerUsername(username);

    // Neo4j has no dirty checking: the winner is persisted explicitly.
    this.gameRepository.save(game);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<Game> getAllGames() {

    return this.gameRepository.findAll();
  }

  /**
   * Wires the four edges of every box to the dots of the board and stores them.
   *
   * @param boxes the box nodes of the game
   */
  private void createEdges(List<Box> boxes) {

    List<Dot> dots = dotRepository.findAll();

    List<Edge> edges = new ArrayList<>();

    for (Box box : boxes) {

      edges.addAll(createBoxEdges(box, dots));
    }

    edgeRepository.saveAll(edges);
  }

  /**
   * Builds the top, bottom, left and right edge of one box, wired to the four dots encoded in its
   * name.
   *
   * @param box the box whose edges are built
   * @param dots every dot of the board
   * @return the four edges of the box, in top, bottom, left, right order
   */
  private List<Edge> createBoxEdges(Box box, List<Dot> dots) {

    String boxName = box.getBoxName();

    Dot firstDot =
        findDot(
            dots, boxName.charAt(FIRST_DOT_LETTER_INDEX), boxName.charAt(FIRST_DOT_NUMBER_INDEX));
    Dot secondDot =
        findDot(
            dots, boxName.charAt(SECOND_DOT_LETTER_INDEX), boxName.charAt(SECOND_DOT_NUMBER_INDEX));
    Dot thirdDot =
        findDot(
            dots, boxName.charAt(THIRD_DOT_LETTER_INDEX), boxName.charAt(THIRD_DOT_NUMBER_INDEX));
    Dot fourthDot =
        findDot(
            dots, boxName.charAt(FOURTH_DOT_LETTER_INDEX), boxName.charAt(FOURTH_DOT_NUMBER_INDEX));

    List<Edge> boxEdges = new ArrayList<>();

    boxEdges.add(createEdge(box, firstDot, secondDot, TOP_EDGE_ORDER));
    boxEdges.add(createEdge(box, thirdDot, fourthDot, BOTTOM_EDGE_ORDER));
    boxEdges.add(createEdge(box, firstDot, thirdDot, LEFT_EDGE_ORDER));
    boxEdges.add(createEdge(box, secondDot, fourthDot, RIGHT_EDGE_ORDER));

    return boxEdges;
  }

  /**
   * Builds one undrawn edge of a box between two dots.
   *
   * @param box the box the edge bounds
   * @param fromDot the dot the edge starts at
   * @param toDot the dot the edge ends at
   * @param order the render order of the edge
   * @return the built edge, not yet stored
   */
  private Edge createEdge(Box box, Dot fromDot, Dot toDot, int order) {

    Edge edge = new Edge();
    edge.setEdgeId(UUID.randomUUID().toString());
    edge.setBox(box);
    edge.setEdgeAvailable(true);
    edge.setFromDot(fromDot);
    edge.setToDot(toDot);
    edge.setOrderEdge(order);
    return edge;
  }

  /**
   * Finds the board dot addressed by the given axis coordinates.
   *
   * @param dots every dot of the board
   * @param xAxis the column coordinate (letter) of the dot
   * @param yAxis the row coordinate (number) of the dot
   * @return the dot with the given coordinates
   */
  private Dot findDot(List<Dot> dots, char xAxis, char yAxis) {

    String xAxisLetter = String.valueOf(xAxis);
    String yAxisNumber = String.valueOf(yAxis);

    return dots.stream()
        .filter(dot -> dot.getXAxis().equals(xAxisLetter) && dot.getYAxis().equals(yAxisNumber))
        .findFirst()
        .orElseThrow();
  }

  /**
   * Creates one box node per board box of the game and hangs them off the game with the
   * {@code HAS_BOX} relationship.
   *
   * @param game the game whose board is materialised
   * @return the stored box nodes of the game
   */
  private List<Box> createBoxes(Game game) {

    List<Box> boxes = new ArrayList<>();

    for (int order = 1; order <= BOARD_SIZE * BOARD_SIZE; order++) {

      int row = (order - 1) / BOARD_SIZE;
      int column = (order - 1) % BOARD_SIZE;

      Box box = new Box();
      box.setBoxId(UUID.randomUUID().toString());
      box.setBoxName(buildBoxName(column, row));
      box.setOrderBox(order);
      box.setBoxAvailable(true);

      boxes.add(box);
    }

    List<Box> storedBoxes = this.boxRepository.saveAll(boxes);

    game.setBoxes(new HashSet<>(storedBoxes));
    this.gameRepository.save(game);

    return storedBoxes;
  }

  /**
   * Builds the name of the box at the given board position: its four corner dots in top-left,
   * top-right, bottom-left, bottom-right order — the convention the render order and the clients
   * expect.
   *
   * @param column the zero-based column index of the box
   * @param row the zero-based row index of the box
   * @return the name encoding the four corner dots of the box
   */
  private String buildBoxName(int column, int row) {

    return dotName(column, row)
        + dotName(column + 1, row)
        + dotName(column, row + 1)
        + dotName(column + 1, row + 1);
  }

  /**
   * Builds the name of the dot at the given board position.
   *
   * @param column the zero-based column index of the dot
   * @param row the zero-based row index of the dot
   * @return the letter and number of the dot
   */
  private String dotName(int column, int row) {

    return String.valueOf((char) (FIRST_COLUMN_LETTER + column)) + (row + 1);
  }

  /**
   * Stores one empty game and returns it.
   *
   * @return the stored game
   */
  private Game saveGame() {

    Game game = new Game();
    game.setId(UUID.randomUUID().toString());
    this.gameRepository.save(game);
    return game;
  }
}
