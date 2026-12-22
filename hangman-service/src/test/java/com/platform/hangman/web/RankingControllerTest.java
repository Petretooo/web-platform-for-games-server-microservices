package com.platform.hangman.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.platform.hangman.dto.RankingDto;
import com.platform.hangman.dto.RankingDtoList;
import com.platform.hangman.service.rank.RankService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Unit tests for {@link RankingController}: the handler hands the ranking rows of the rank
 * service straight back as the response body, selected by the period parameter.
 */
class RankingControllerTest {

  private static final int EXPECTED_ROWS = 1;

  @Mock private RankService rankService;

  private RankingController controller;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    controller = new RankingController(rankService);
  }

  @Test
  void shouldGetTopTen() {

    RankingDtoList dtoList = new RankingDtoList();
    RankingDto dto =
        new RankingDto(
            "rank-id", "user-id", "player", "word", 500, java.time.LocalDate.parse("2026-12-18"));
    dtoList.setDtoList(List.of(dto));
    when(rankService.getAllTimeRankings()).thenReturn(dtoList);

    ResponseEntity<List<RankingDto>> response = controller.listRankings("all-time");

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(EXPECTED_ROWS, response.getBody().size());
    assertEquals(dto, response.getBody().get(0));
  }

  @Test
  void shouldGetTopForMonth() {

    RankingDtoList dtoList = new RankingDtoList();
    RankingDto dto =
        new RankingDto(
            "rank-id", "user-id", "player", "word", 500, java.time.LocalDate.parse("2026-12-18"));
    dtoList.setDtoList(List.of(dto));
    when(rankService.getMonthlyRankings()).thenReturn(dtoList);

    ResponseEntity<List<RankingDto>> response = controller.listRankings("month");

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertEquals(EXPECTED_ROWS, response.getBody().size());
    assertEquals(dto, response.getBody().get(0));
  }
}
