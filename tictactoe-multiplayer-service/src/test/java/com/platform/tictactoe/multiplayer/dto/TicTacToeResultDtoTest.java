package com.platform.tictactoe.multiplayer.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Wire-contract tests for {@link TicTacToeResultDto}: the game check result the tictactoe game
 * service posts back must deserialize from its JSON shape — including the draw flag, which the
 * game service serializes under the {@code draw} key (not {@code isDraw}) — and serialize back
 * with the same field names.
 */
class TicTacToeResultDtoTest {

  private static final String SENDER_ID = "alice";

  private static final String WINNER_ID = "winner-user";

  private static final String LOSER_ID = "loser-user";

  private static final String FIRST_SQUARE = "square-0";

  private static final String SECOND_SQUARE = "square-1";

  private static final String RESULT_JSON =
      """
      {
        "senderId": "alice",
        "winnerId": "winner-user",
        "loserId": "loser-user",
        "squares": ["square-0", "square-1"],
        "tryAgain": true,
        "draw": false
      }
      """;

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  void testTheResultJsonDeserializesIntoTheDto() throws Exception {

    TicTacToeResultDto resultsDto = objectMapper.readValue(RESULT_JSON, TicTacToeResultDto.class);

    String senderId = resultsDto.getSenderId();
    assertThat(senderId).isEqualTo(SENDER_ID);
    String winnerId = resultsDto.getWinnerId();
    assertThat(winnerId).isEqualTo(WINNER_ID);
    String loserId = resultsDto.getLoserId();
    assertThat(loserId).isEqualTo(LOSER_ID);
    List<String> squares = resultsDto.getSquares();
    assertThat(squares).containsExactly(FIRST_SQUARE, SECOND_SQUARE);
    boolean tryAgain = resultsDto.isTryAgain();
    assertThat(tryAgain).isTrue();
    boolean isDraw = resultsDto.isDraw();
    assertThat(isDraw).isFalse();
  }

  @Test
  void testTheDrawFlagRoundTripsThroughTheJsonPropertyName() throws Exception {

    String drawResultJson =
        """
        {
          "senderId": "alice",
          "tryAgain": false,
          "draw": true
        }
        """;

    TicTacToeResultDto resultsDto =
        objectMapper.readValue(drawResultJson, TicTacToeResultDto.class);

    boolean isDraw = resultsDto.isDraw();
    assertThat(isDraw).isTrue();
  }

  @Test
  void testTheResultSerializesBackWithTheWireFieldNames() throws Exception {

    TicTacToeResultDto resultsDto = new TicTacToeResultDto();
    resultsDto.setSenderId(SENDER_ID);
    resultsDto.setWinnerId(WINNER_ID);
    resultsDto.setSquares(List.of(FIRST_SQUARE));

    String resultJson = objectMapper.writeValueAsString(resultsDto);

    assertThat(resultJson).contains("\"senderId\":\"alice\"");
    assertThat(resultJson).contains("\"winnerId\":\"winner-user\"");
    assertThat(resultJson).contains("\"squares\":[\"square-0\"]");
  }
}
