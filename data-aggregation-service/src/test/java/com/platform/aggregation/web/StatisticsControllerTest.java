package com.platform.aggregation.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.aggregation.dto.StatsDto;
import com.platform.aggregation.service.consumer.StatsService;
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
 * Unit tests for {@link StatisticsController}: the endpoint delegates to the stats service and
 * hands its aggregated result back as a 200 response, filtered by {@code gameTitle} when given.
 */
@ExtendWith(MockitoExtension.class)
class StatisticsControllerTest {

  private static final String GAME_TITLE = "TICTACTOE";

  private static final int SINGLE_ELEMENT_COUNT = 1;

  @Mock private StatsService statsService;

  @InjectMocks private StatisticsController controller;

  @Test
  void testListStatisticsReturnsTheAggregatedStats() {

    StatsDto aggregatedStats = new StatsDto("tictactoe", "multiplayer", 1);
    List<StatsDto> statsDtos = List.of(aggregatedStats);
    when(statsService.findAll()).thenReturn(statsDtos);

    ResponseEntity<List<StatsDto>> response = controller.listStatistics(null, 1, 20);

    verify(statsService).findAll();
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    List<StatsDto> responseBody = response.getBody();
    int statCount = responseBody.size();
    assertThat(statCount).isEqualTo(SINGLE_ELEMENT_COUNT);
  }

  @Test
  void testListStatisticsByTitleDelegatesAndReturnsTheStats() {

    StatsDto aggregatedStats = new StatsDto("tictactoe", "multiplayer", 1);
    List<StatsDto> statsDtos = List.of(aggregatedStats);
    when(statsService.findAllByGameTitle(GAME_TITLE)).thenReturn(statsDtos);

    ResponseEntity<List<StatsDto>> response = controller.listStatistics(GAME_TITLE, 1, 20);

    verify(statsService).findAllByGameTitle(GAME_TITLE);
    HttpStatusCode responseStatus = response.getStatusCode();
    assertThat(responseStatus).isEqualTo(HttpStatus.OK);

    List<StatsDto> responseBody = response.getBody();
    assertThat(responseBody).containsExactlyElementsOf(statsDtos);
  }
}
