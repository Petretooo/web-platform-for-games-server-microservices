package com.platform.dotsandboxes.dto;

import com.platform.dotsandboxes.util.GameMode;
import com.platform.dotsandboxes.util.GameTitle;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The stats record published for every endpoint hit and consumed by the data-aggregation service.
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
   * The mode the game is played in.
   */
  private GameMode gameMode;

  /**
   * The id of the user the record belongs to, null for room-level records.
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
