package com.platform.hangman.dto;

import com.platform.common.event.EventEnvelope;
import com.platform.hangman.util.GameMode;
import com.platform.hangman.util.GameTitle;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The record published to the stats topic every time a game endpoint is hit, and consumed back from
 * the data aggregation service to acknowledge processing. The {@link #envelope} carries the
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
   * @param gameMode the way the game is played
   * @param userId the user the record belongs to, or {@code null}
   * @param endpoint the endpoint that was hit
   * @param status the processing status of the record
   */
  public GameRecord(
      GameTitle gameTitle, GameMode gameMode, String userId, String endpoint, String status) {
    this.gameTitle = gameTitle;
    this.gameMode = gameMode;
    this.userId = userId;
    this.endpoint = endpoint;
    this.status = status;
  }

  /** The game the record belongs to. */
  private GameTitle gameTitle;

  /** The way the game is played. */
  private GameMode gameMode;

  /** The user the record belongs to, empty when the record is not user-bound. */
  private String userId;

  /** The endpoint that was hit. */
  private String endpoint;

  /** The processing status of the record. */
  private String status;

  /** The versioned event envelope (EVT-02); {@code null} on legacy records. */
  private EventEnvelope envelope;
}
