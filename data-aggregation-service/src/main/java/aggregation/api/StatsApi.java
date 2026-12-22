package aggregation.api;

import aggregation.dto.StatsDto;
import aggregation.service.consumer.StatsService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import platform.common.api.PageSlice;

/**
 * REST surface of the data-aggregation service: the aggregated popularity per game title and mode,
 * either for every game or for one title. The endpoints stay thin — they delegate to the stats
 * service and hand its result back.
 */
@Validated
@RestController
@RequestMapping(StatsApi.STATS_BASE_PATH)
public class StatsApi {

  /**
   * Base path of the stats collection.
   */
  static final String STATS_BASE_PATH = "/api/v1/stats";

  /**
   * Stats service serving the aggregated popularity.
   */
  private final StatsService statsService;

  /**
   * Constructs the stats API over the stats service.
   *
   * @param statsService the service serving the aggregated popularity
   */
  public StatsApi(StatsService statsService) {
    this.statsService = statsService;
  }

  /**
   * Returns the aggregated stats for every game.
   *
   * @return the 200 response carrying the aggregated stats
   */
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<StatsDto>> getAllStats(
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<StatsDto> statsDtos = PageSlice.slice(statsService.findAll(), page, size);
    return ResponseEntity.ok(statsDtos);
  }

  /**
   * Returns the aggregated stats of the game with the given title.
   *
   * @param gameTitle the title of the game to look up
   * @return the 200 response carrying the aggregated stats of the title
   */
  @GetMapping(value = "/{title}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<StatsDto>> getStatsByTitle(
      @PathVariable("title") @NotBlank @Size(max = 100) String gameTitle,
      @RequestParam(defaultValue = "1") @Min(1) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(PageSlice.MAX_SIZE) int size) {

    List<StatsDto> statsDtos =
        PageSlice.slice(statsService.findAllByGameTitle(gameTitle), page, size);
    return ResponseEntity.ok(statsDtos);
  }
}
