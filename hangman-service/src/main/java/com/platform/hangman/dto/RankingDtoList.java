package com.platform.hangman.dto;

import java.util.List;
import lombok.Data;

/**
 * The wrapper sent by the leaderboard endpoints: the page of ranking rows as a list.
 */
@Data
public class RankingDtoList {

  /** The ranking rows of the requested page. */
  private List<RankingDto> dtoList;
}
