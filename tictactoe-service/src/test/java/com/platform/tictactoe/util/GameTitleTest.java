package com.platform.tictactoe.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameTitle}: the enum carries the three games of the platform, and the
 * names travel in the stats records.
 */
class GameTitleTest {

  @Test
  void testEveryTitleIsPresent() {

    GameTitle[] titles = GameTitle.values();

    assertThat(titles).containsExactly(GameTitle.HANGMAN, GameTitle.CHESS, GameTitle.TICTACTOE);
  }

  @Test
  void testValueOfResolvesEveryTitleByItsName() {

    assertThat(GameTitle.valueOf("HANGMAN")).isEqualTo(GameTitle.HANGMAN);
    assertThat(GameTitle.valueOf("CHESS")).isEqualTo(GameTitle.CHESS);
    assertThat(GameTitle.valueOf("TICTACTOE")).isEqualTo(GameTitle.TICTACTOE);
  }
}
