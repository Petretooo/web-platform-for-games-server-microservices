package com.platform.tictactoe.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.tictactoe.rules.TicTacToeRules.Outcome;
import com.platform.tictactoe.rules.TicTacToeRules.Outcome.OutcomeKind;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link TicTacToeRules}: the pure board rules, exercised without any service,
 * repository or client (CODE-01).
 */
class TicTacToeRulesTest {

  private static final String FIRST_USER_ID = "first-user";

  private static final String SECOND_USER_ID = "second-user";

  @Test
  void testEvaluateSquaresDetectsTopRowWin() {

    List<String> board = Arrays.asList("X", "X", "X", "O", "O", null, null, null, null);

    Outcome outcome = TicTacToeRules.evaluateSquares(board);

    assertThat(outcome.kind()).isEqualTo(OutcomeKind.WIN);
    assertThat(outcome.winningMark()).isEqualTo("X");
  }

  @Test
  void testEvaluateSquaresDetectsDiagonalWin() {

    List<String> board = Arrays.asList("O", "X", "X", "X", "O", null, null, null, "O");

    Outcome outcome = TicTacToeRules.evaluateSquares(board);

    assertThat(outcome.kind()).isEqualTo(OutcomeKind.WIN);
    assertThat(outcome.winningMark()).isEqualTo("O");
  }

  @Test
  void testEvaluateSquaresDetectsDrawOnlyOnFullBoardWithoutWinner() {

    List<String> board = Arrays.asList("X", "O", "X", "O", "X", "O", "O", "X", "O");

    Outcome outcome = TicTacToeRules.evaluateSquares(board);

    assertThat(outcome.kind()).isEqualTo(OutcomeKind.DRAW);
    assertThat(outcome.winningMark()).isNull();
  }

  @Test
  void testEvaluateSquaresTreatsFullBoardWithWinnerAsWinNotDraw() {

    List<String> board = Arrays.asList("X", "X", "X", "O", "O", "X", "O", "X", "O");

    Outcome outcome = TicTacToeRules.evaluateSquares(board);

    assertThat(outcome.kind()).isEqualTo(OutcomeKind.WIN);
    assertThat(outcome.winningMark()).isEqualTo("X");
  }

  @Test
  void testEvaluateSquaresTreatsPartialBoardAsOngoing() {

    Outcome outcome = TicTacToeRules.evaluateSquares(TicTacToeRules.toSquares("X.O......"));

    assertThat(outcome.kind()).isEqualTo(OutcomeKind.ONGOING);
  }

  @Test
  void testIsValidSquareAcceptsSingleDigitsInRange() {

    assertThat(TicTacToeRules.isValidSquare("0")).isTrue();
    assertThat(TicTacToeRules.isValidSquare("8")).isTrue();
    assertThat(TicTacToeRules.isValidSquare(" 4 ")).isTrue();
  }

  @Test
  void testIsValidSquareRejectsMalformedAndOutOfRangeMoves() {

    assertThat(TicTacToeRules.isValidSquare(null)).isFalse();
    assertThat(TicTacToeRules.isValidSquare("")).isFalse();
    assertThat(TicTacToeRules.isValidSquare("9")).isFalse();
    assertThat(TicTacToeRules.isValidSquare("10")).isFalse();
    assertThat(TicTacToeRules.isValidSquare("a")).isFalse();
    assertThat(TicTacToeRules.isValidSquare("-1")).isFalse();
  }

  @Test
  void testExpectedPlayerDerivesTurnFromServerBoard() {

    assertThat(TicTacToeRules.expectedPlayerId(".........", FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo(FIRST_USER_ID);
    assertThat(TicTacToeRules.expectedPlayerId("X........", FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo(SECOND_USER_ID);
    assertThat(TicTacToeRules.expectedPlayerId("XO.......", FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo(FIRST_USER_ID);
  }

  @Test
  void testApplyMoveMarksTheSquare() {

    assertThat(TicTacToeRules.applyMove(".........", 4, 'X')).isEqualTo("....X....");
  }

  @Test
  void testIsTerminalCoversWinnerFullBoardAndWinningLine() {

    assertThat(TicTacToeRules.isTerminal(".........", null)).isFalse();
    assertThat(TicTacToeRules.isTerminal(".........", "someone")).isTrue();
    assertThat(TicTacToeRules.isTerminal("XOXXOOOXX", null)).isTrue();
    assertThat(TicTacToeRules.isTerminal("XXXOO....", null)).isTrue();
  }

  @Test
  void testToSquaresRendersEmptySquaresAsNull() {

    assertThat(TicTacToeRules.toSquares("X.O......"))
        .containsExactly("X", null, "O", null, null, null, null, null, null);
  }
}
