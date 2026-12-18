package hangman.api;

import hangman.dto.RankingDto;
import hangman.service.rank.RankService;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The REST surface over the hangman leaderboard: the top ten all-time entries and the top entries
 * of the current month. The handlers stay thin — the rank service performs all the logic.
 */
@RestController
@RequestMapping("/api/v1/rank")
public class RankApi {

  /**
   * The service managing the leaderboard.
   */
  private final RankService rankService;

  /**
   * Constructs the controller over the rank service.
   *
   * @param rankService the service managing the leaderboard
   */
  public RankApi(RankService rankService) {
    this.rankService = rankService;
  }

  /**
   * Returns the top ten leaderboard entries of all time.
   *
   * @return the top ten ranking rows
   */
  @GetMapping(value = "/topTen", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<RankingDto>> getTopTen() {

    List<RankingDto> rankList = rankService.getRankList().getDtoList();
    return ResponseEntity.ok(rankList);
  }

  /**
   * Returns the top leaderboard entries of the current month.
   *
   * @return the ranking rows of the month
   */
  @GetMapping(value = "/topMonth", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<RankingDto>> getTopForMonth() {

    List<RankingDto> rankList = rankService.getRankByMonth().getDtoList();
    return ResponseEntity.ok(rankList);
  }
}
