package com.platform.dotsandboxes.service.game;

import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.repository.box.BoxRepository;
import com.platform.dotsandboxes.repository.dot.DotRepository;
import com.platform.dotsandboxes.repository.edge.EdgeRepository;
import com.platform.dotsandboxes.repository.game.DotsAndBoxesGameRepository;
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
  public Game getGame(String gameId) {

    return this.gameRepository
        .findById(gameId)
        .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + gameId));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void deleteGame(String gameId) {

    this.gameRepository.deleteGameGraph(gameId);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void updateGameWinner(String gameId, String username) {

    Game game =
        this.gameRepository
            .findById(gameId)
            .orElseThrow(() -> new EntityNotFoundException(GAME_NOT_FOUND_MESSAGE + gameId));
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

  private void createEdges(List<Box> boxes) {

    List<Dot> dots = dotRepository.findAll();

    List<Edge> edges = new ArrayList<>();

    for (Box box : boxes) {

      edges.addAll(createBoxEdges(box, dots));
    }

    edgeRepository.saveAll(edges);
  }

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

  private Dot findDot(List<Dot> dots, char xAxis, char yAxis) {

    String xAxisLetter = String.valueOf(xAxis);
    String yAxisNumber = String.valueOf(yAxis);

    return dots.stream()
        .filter(dot -> dot.getXAxis().equals(xAxisLetter) && dot.getYAxis().equals(yAxisNumber))
        .findFirst()
        .orElseThrow();
  }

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

  private String buildBoxName(int column, int row) {

    return dotName(column, row)
        + dotName(column + 1, row)
        + dotName(column, row + 1)
        + dotName(column + 1, row + 1);
  }

  private String dotName(int column, int row) {

    return String.valueOf((char) (FIRST_COLUMN_LETTER + column)) + (row + 1);
  }

  private Game saveGame() {
    Game game = new Game();
    game.setId(UUID.randomUUID().toString());
    this.gameRepository.save(game);
    return game;
  }
}
