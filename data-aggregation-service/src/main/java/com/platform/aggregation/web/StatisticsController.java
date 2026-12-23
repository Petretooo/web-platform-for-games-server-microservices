package com.platform.aggregation.web;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.service.consumer.StatsService;
import com.platform.common.api.PageSlice;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST surface of the data-aggregation service: the aggregated popularity per game title and mode,
 * under {@code /api/v1/statistics}. The {@code gameTitle} query parameter filters to one title;
 * without it every game is returned. The endpoint stays thin — it delegates to the stats service
 * and hands its result back.
 */
@Validated
@RestController
@RequestMapping(StatisticsController.STATISTICS_BASE_PATH)
@Tag(name = "Statistics", description = "Aggregate game-popularity statistics")
public class StatisticsController {

  /**
   * Base path of the statistics collection.
   */
  static final String STATISTICS_BASE_PATH = "/api/v1/statistics";

  /**
   * Stats service serving the aggregated popularity.
   */
  private final StatsService statsService;

  /**
   * Constructs the statistics controller over the stats service.
   *
   * @param statsService the service serving the aggregated popularity
   */
  public StatisticsController(StatsService statsService) {
    this.statsService = statsService;
  }

  /**
   * Returns one bounded page of aggregated stats, optionally filtered to one game title.
   *
   * @param gameTitle the title of the game to filter by, or absent for every game
   * @param page the 1-based page number
   * @param size the page size
   * @return the 200 response carrying the aggregated stats
   */
  @Operation(
      summary =
          "Returns one bounded page of aggregated stats, optionally filtered to one game title")
  @SecurityRequirements
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<StatsDto>> listStatistics(
      @RequestParam(required = false) @Size(max = 100) String gameTitle,
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<StatsDto> statsDtos =
        gameTitle == null || gameTitle.isBlank()
            ? PageSlice.slice(statsService.findAll(), page, size)
            : PageSlice.slice(statsService.findAllByGameTitle(gameTitle), page, size);
    return ResponseEntity.ok(statsDtos);
  }
}
