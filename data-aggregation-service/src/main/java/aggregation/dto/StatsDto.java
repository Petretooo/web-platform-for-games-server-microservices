package aggregation.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The aggregated stats of one game title and mode, served by the stats API with the popularity
 * counters of the group summed.
 */
@Getter
@Setter
@NoArgsConstructor
public class StatsDto {

  /**
   * The game the aggregated rows belong to.
   */
  private String gameTitle;

  /**
   * The game mode the aggregated rows happened in.
   */
  private String gameMode;

  /**
   * Popularity summed over the rows of the title-and-mode group.
   */
  private int popularityCounter;
}
