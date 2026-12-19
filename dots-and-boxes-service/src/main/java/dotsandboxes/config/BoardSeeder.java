package dotsandboxes.config;

import dotsandboxes.model.Dot;
import dotsandboxes.repository.dot.DotRepository;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds the dots of the board graph into Neo4j at service start: the 7×7 grid of corner nodes
 * every game's edges connect. Replaces the Flyway dot seed of the MySQL schema. The seeding is
 * idempotent — a dot already stored under the same coordinates is kept as it is, so restarting
 * the service never duplicates the board.
 */
@Component
public class BoardSeeder implements ApplicationRunner {

  /**
   * The first column letter of the board.
   */
  private static final char FIRST_COLUMN_LETTER = 'A';

  /**
   * The number of dots per board side: one more than the boxes per side.
   */
  private static final int GRID_SIZE = 7;

  /**
   * The repository persisting the dots of the board.
   */
  private final DotRepository dotRepository;

  /**
   * Constructs the seeder over the dot repository.
   *
   * @param dotRepository the repository persisting the dots of the board
   */
  public BoardSeeder(DotRepository dotRepository) {

    this.dotRepository = dotRepository;
  }

  /**
   * Seeds the whole dot grid.
   *
   * @param args the application arguments; unused
   */
  @Override
  public void run(ApplicationArguments args) {

    for (int column = 0; column < GRID_SIZE; column++) {
      for (int row = 0; row < GRID_SIZE; row++) {
        seedDot(column, row);
      }
    }
  }

  /**
   * Seeds one dot of the grid when no dot is stored under its coordinates yet.
   *
   * @param column the zero-based column index of the dot
   * @param row the zero-based row index of the dot
   */
  private void seedDot(int column, int row) {

    String xAxis = String.valueOf((char) (FIRST_COLUMN_LETTER + column));
    String yAxis = String.valueOf(row + 1);

    boolean alreadySeeded = dotRepository.findByXAxisAndYAxis(xAxis, yAxis).isPresent();
    if (!alreadySeeded) {
      this.dotRepository.save(new Dot(UUID.randomUUID().toString(), xAxis, yAxis));
    }
  }
}
