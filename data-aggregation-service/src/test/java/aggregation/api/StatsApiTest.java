package aggregation.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import aggregation.dto.StatsDto;
import aggregation.service.consumer.StatsService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link StatsApi}: both endpoints delegate to the stats service and hand its
 * aggregated result back as a 200 response.
 */
@ExtendWith(MockitoExtension.class)
class StatsApiTest {

  private static final String GAME_TITLE = "TICTACTOE";

  private static final int SINGLE_ELEMENT_COUNT = 1;

  @Mock private StatsService statsService;

  @InjectMocks private StatsApi statsApi;

  @Test
  void testGetAllStatsReturnsTheAggregatedStats() {

    StatsDto aggregatedStats = new StatsDto("tictactoe", "multiplayer", 1);
    List<StatsDto> statsDtos = List.of(aggregatedStats);
    when(statsService.findAll()).thenReturn(statsDtos);

    ResponseEntity<List<StatsDto>> response = statsApi.getAllStats(1, 20);

    verify(statsService).findAll();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    List<StatsDto> responseBody = response.getBody();
    int statCount = responseBody.size();
    assertThat(statCount).isEqualTo(SINGLE_ELEMENT_COUNT);
  }

  @Test
  void testGetStatsByTitleDelegatesAndReturnsTheStats() {

    StatsDto aggregatedStats = new StatsDto("tictactoe", "multiplayer", 1);
    List<StatsDto> statsDtos = List.of(aggregatedStats);
    when(statsService.findAllByGameTitle(GAME_TITLE)).thenReturn(statsDtos);

    ResponseEntity<List<StatsDto>> response = statsApi.getStatsByTitle(GAME_TITLE, 1, 20);

    verify(statsService).findAllByGameTitle(GAME_TITLE);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    List<StatsDto> responseBody = response.getBody();
    assertThat(responseBody).containsExactlyElementsOf(statsDtos);
  }
}
