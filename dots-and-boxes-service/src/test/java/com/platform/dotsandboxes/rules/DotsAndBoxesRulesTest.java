package com.platform.dotsandboxes.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.rules.DotsAndBoxesRules.GameOutcome;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link DotsAndBoxesRules}: the pure board rules, exercised without any service,
 * repository or client (CODE-01).
 */
class DotsAndBoxesRulesTest {

  private static final String FIRST_USER_ID = "first-user";

  private static final String SECOND_USER_ID = "second-user";

  @Test
  void testIsValidEdgePositionAcceptsAdjacentInBoundsDots() {

    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1-A2")).isTrue();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1-B1")).isTrue();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("G7-F7")).isTrue();
  }

  @Test
  void testIsValidEdgePositionRejectsMalformedOutOfBoundsAndDiagonalMoves() {

    assertThat(DotsAndBoxesRules.isValidEdgePosition(null)).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1")).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1-A3")).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1-B2")).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("H1-H2")).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A8-A9")).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1-A2X")).isFalse();
    assertThat(DotsAndBoxesRules.isValidEdgePosition("A1A2")).isFalse();
  }

  @Test
  void testIsCorrectEdgeMatchesEitherEndpointOrientation() {

    Dot a1 = dot("A", "1");
    Dot a2 = dot("A", "2");

    assertThat(DotsAndBoxesRules.isCorrectEdge("A1-A2", a1, a2)).isTrue();
    assertThat(DotsAndBoxesRules.isCorrectEdge("A2-A1", a1, a2)).isTrue();
    assertThat(DotsAndBoxesRules.isCorrectEdge("A1-B1", a1, a2)).isFalse();
    assertThat(DotsAndBoxesRules.isCorrectEdge("A1-A2", null, a2)).isFalse();
  }

  @Test
  void testCountBoxesOwnedByCountsOnlyThePlayersBoxes() {

    Box firstBox = box("first-user");
    Box secondBox = box("second-user");
    Box unclaimed = box(null);

    assertThat(
            DotsAndBoxesRules.countBoxesOwnedBy(
                List.of(firstBox, secondBox, unclaimed), "FIRST-USER"))
        .isEqualTo(1);
    assertThat(
            DotsAndBoxesRules.countBoxesOwnedBy(
                List.of(firstBox, secondBox, unclaimed), "second-user"))
        .isEqualTo(1);
  }

  @Test
  void testNextTurnUserIdKeepsTurnOnBoxCompletionAndPassesItOtherwise() {

    assertThat(
            DotsAndBoxesRules.nextTurnUserId(
                FIRST_USER_ID, SECOND_USER_ID, FIRST_USER_ID, true, true))
        .isEqualTo(FIRST_USER_ID);
    assertThat(
            DotsAndBoxesRules.nextTurnUserId(
                FIRST_USER_ID, SECOND_USER_ID, FIRST_USER_ID, true, false))
        .isEqualTo(SECOND_USER_ID);
    assertThat(
            DotsAndBoxesRules.nextTurnUserId(
                FIRST_USER_ID, SECOND_USER_ID, SECOND_USER_ID, true, false))
        .isEqualTo(FIRST_USER_ID);
    assertThat(
            DotsAndBoxesRules.nextTurnUserId(
                FIRST_USER_ID, SECOND_USER_ID, FIRST_USER_ID, false, false))
        .isNull();
  }

  @Test
  void testDecideWinnerComparesBoxScores() {

    assertThat(DotsAndBoxesRules.decideWinner(5, 3)).isEqualTo(GameOutcome.FIRST_PLAYER_WINS);
    assertThat(DotsAndBoxesRules.decideWinner(2, 4)).isEqualTo(GameOutcome.SECOND_PLAYER_WINS);
    assertThat(DotsAndBoxesRules.decideWinner(3, 3)).isEqualTo(GameOutcome.DRAW);
  }

  @Test
  void testResolveColorsMapOwnersToPlayerColors() {

    assertThat(DotsAndBoxesRules.resolveEdgeColor(FIRST_USER_ID, FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo("red");
    assertThat(DotsAndBoxesRules.resolveEdgeColor(SECOND_USER_ID, FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo("blue");
    assertThat(DotsAndBoxesRules.resolveEdgeColor(null, FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo("whitesmoke");
    assertThat(DotsAndBoxesRules.resolveBoxColor(FIRST_USER_ID, FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo("#e74a4a6c");
    assertThat(DotsAndBoxesRules.resolveBoxColor(SECOND_USER_ID, FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo("#4a4de76c");
    assertThat(DotsAndBoxesRules.resolveBoxColor(null, FIRST_USER_ID, SECOND_USER_ID))
        .isEqualTo("#ffffff46");
  }

  @Test
  void testEdgesOfBoxFiltersByBoxId() {

    Box box = box("first-user");
    box.setBoxId("box-1");
    Edge ownEdge = new Edge();
    ownEdge.setBox(box);
    Box otherBox = box("second-user");
    otherBox.setBoxId("box-2");
    Edge otherEdge = new Edge();
    otherEdge.setBox(otherBox);

    assertThat(DotsAndBoxesRules.edgesOfBox(List.of(ownEdge, otherEdge), box))
        .containsExactly(ownEdge);
  }

  private static Dot dot(String xAxis, String yAxis) {

    Dot dot = new Dot();
    dot.setXAxis(xAxis);
    dot.setYAxis(yAxis);
    return dot;
  }

  private static Box box(String userId) {

    Box box = new Box();
    box.setUserId(userId);
    return box;
  }
}
