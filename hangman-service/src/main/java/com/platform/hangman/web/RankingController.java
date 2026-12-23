package com.platform.hangman.web;

import com.platform.hangman.dto.RankingDto;
import com.platform.hangman.service.rank.RankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the hangman leaderboard, {@code /api/v1/hangman/rankings}: the top ten
 * all-time entries and the top entries of the current month, selected with the {@code period}
 * query parameter. The handlers stay thin — the rank service performs all the logic.
 */
@Validated
@RestController
@RequestMapping(RankingController.RANKINGS_BASE_PATH)
@Tag(name = "Hangman Rankings", description = "Hangman leaderboard")
public class RankingController {

  /**
   * Base path of the rankings collection.
   */
  static final String RANKINGS_BASE_PATH = "/api/v1/hangman/rankings";

  /**
   * The period covering every ranking entry ever recorded.
   */
  static final String PERIOD_ALL_TIME = "all-time";

  /**
   * The period covering only the current month.
   */
  static final String PERIOD_MONTH = "month";

  /**
   * The service managing the leaderboard.
   */
  private final RankService rankService;

  /**
   * Constructs the controller over the rank service.
   *
   * @param rankService the service managing the leaderboard
   */
  public RankingController(RankService rankService) {
    this.rankService = rankService;
  }

  /**
   * Returns the top ten leaderboard entries for the requested period.
   *
   * @param period {@code all-time} (default) or {@code month}
   * @return the top ten ranking rows of the period
   */
  @Operation(summary = "Returns the top ten leaderboard entries for the requested period")
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<RankingDto>> listRankings(
      @RequestParam(defaultValue = PERIOD_ALL_TIME) String period) {

    List<RankingDto> rankList =
        PERIOD_MONTH.equals(period)
            ? rankService.getMonthlyRankings().getDtoList()
            : rankService.getAllTimeRankings().getDtoList();
    return ResponseEntity.ok(rankList);
  }
}
