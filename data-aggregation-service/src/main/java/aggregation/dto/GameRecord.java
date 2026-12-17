package aggregation.dto;

import aggregation.util.GameMode;
import aggregation.util.GameTitle;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One game record consumed from the per-game Kafka topics: which game and mode the event happened
 * in, who produced it and where. The record itself carries no payload beyond these wire fields.
 */
@Getter
@Setter
@NoArgsConstructor
public class GameRecord {

  /**
   * The game the record belongs to.
   */
  @JsonProperty private GameTitle gameTitle;

  /**
   * The game mode the record happened in.
   */
  @JsonProperty private GameMode gameMode;

  /**
   * Wire field: the id of the user the record was produced for.
   */
  @JsonProperty private String userId;

  /**
   * Wire field: the endpoint that produced the record.
   */
  @JsonProperty private String endpoint;

  /**
   * Wire field: the status carried by status records on the aggregation topic.
   */
  @JsonProperty private String status;
}
