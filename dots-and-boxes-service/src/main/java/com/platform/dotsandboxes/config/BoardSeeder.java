package com.platform.dotsandboxes.config;

import com.platform.dotsandboxes.repository.dot.DotRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Seeds the dots of the board graph into Neo4j at service start: the 7×7 grid of corner nodes
 * every game's edges connect. Replaces the Flyway dot seed of the MySQL schema. The seeding is
 * idempotent — each dot is written with a {@code MERGE} on its coordinates (DB-06), so two
 * concurrent startups converge on exactly 49 unique dots instead of racing a find-then-insert
 * check. Runs after {@link GraphMigrationRunner}, which creates the unique coordinate
 * constraint the MERGE relies on.
 */
@Component
@Order(2)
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

  private void seedDot(int column, int row) {

    String xAxis = String.valueOf((char) (FIRST_COLUMN_LETTER + column));
    String yAxis = String.valueOf(row + 1);

    // Deterministic id: the MERGE only assigns it on first creation, so a dot
    // seeded by any startup carries the same id for its coordinates.
    this.dotRepository.seedDot(xAxis, yAxis, "dot-" + xAxis + yAxis);
  }
}
