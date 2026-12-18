package hangman.dto;

import hangman.util.GameMode;
import hangman.util.GameTitle;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The record published to the stats topic every time a game endpoint is hit, and consumed back from
 * the data aggregation service to acknowledge processing.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GameRecord {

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
}
