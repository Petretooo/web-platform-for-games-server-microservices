package com.platform.aggregation.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameTitle}: the pipeline consumes records for exactly four games, and each
 * must resolve from its name for the record wire payloads.
 */
class GameTitleTest {

  private static final String DOTSANDBOXES_NAME = "DOTSANDBOXES";

  @Test
  void testTitlesAreHangmanChessTicTacToeAndDotsAndBoxes() {

    GameTitle[] titles = GameTitle.values();

    assertThat(titles)
        .containsExactly(
            GameTitle.HANGMAN, GameTitle.CHESS, GameTitle.TICTACTOE, GameTitle.DOTSANDBOXES);
  }

  @Test
  void testTitleResolvesFromItsName() {

    GameTitle title = GameTitle.valueOf(DOTSANDBOXES_NAME);

    assertThat(title).isEqualTo(GameTitle.DOTSANDBOXES);
  }
}
