package com.platform.tictactoe.dto;

import com.platform.tictactoe.util.GameMode;
import com.platform.tictactoe.util.GameTitle;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
