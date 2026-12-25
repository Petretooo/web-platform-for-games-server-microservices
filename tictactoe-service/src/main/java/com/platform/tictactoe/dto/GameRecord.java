package com.platform.tictactoe.dto;

import com.platform.common.event.EventEnvelope;
import com.platform.tictactoe.util.GameMode;
import com.platform.tictactoe.util.GameTitle;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The stats record published to the game-stats topic and read back from the aggregation status
 * topic. Wire contract: the field names must not change. The {@link #envelope} carries the
 * versioned event metadata (EVT-02); payload fields are unchanged.
 */
@Data
@NoArgsConstructor
public class GameRecord {

  /**
   * Constructs a record from its payload fields, without an envelope; producers stamp one via
   * {@link #setEnvelope(EventEnvelope)}.
   *
   * @param gameTitle the game the record belongs to
   * @param gameMode the mode the game was played in
   * @param userId the user the record belongs to, or {@code null}
   * @param endpoint the endpoint the record was published for
   * @param status the processing status reported by the aggregation service
   */
  public GameRecord(
      GameTitle gameTitle, GameMode gameMode, String userId, String endpoint, String status) {
    this.gameTitle = gameTitle;
    this.gameMode = gameMode;
    this.userId = userId;
    this.endpoint = endpoint;
    this.status = status;
  }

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

  /** The versioned event envelope (EVT-02); {@code null} on legacy records. */
  private EventEnvelope envelope;
}
