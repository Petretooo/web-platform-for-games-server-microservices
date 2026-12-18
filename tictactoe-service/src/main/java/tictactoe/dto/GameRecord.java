package tictactoe.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tictactoe.utils.GameMode;
import tictactoe.utils.GameTitle;

/**
 * The stats record published to the game-stats topic and read back from the aggregation status
 * topic. Wire contract: the field names must not change.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GameRecord {

  /**
   * The game the record belongs to.
   */
  private GameTitle gameTitle;

  /**
   * The mode the game was played in.
   */
  private GameMode gameMode;

  /**
   * The user the record belongs to; null for room-level records.
   */
  private String userId;

  /**
   * The endpoint the record was published for.
   */
  private String endpoint;

  /**
   * The processing status reported by the aggregation service.
   */
  private String status;
}
