package com.platform.dotsandboxes.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameTitle}: the enum carries the games of the platform, and the names
 * travel in the stats records.
 */
class GameTitleTest {

  @Test
  void testEveryTitleIsPresent() {

    GameTitle[] titles = GameTitle.values();

    assertThat(titles)
        .containsExactly(
            GameTitle.HANGMAN, GameTitle.CHESS, GameTitle.TICTACTOE, GameTitle.DOTSANDBOXES);
  }

  @Test
  void testValueOfResolvesEveryTitleByItsName() {

    assertThat(GameTitle.valueOf("HANGMAN")).isEqualTo(GameTitle.HANGMAN);
    assertThat(GameTitle.valueOf("CHESS")).isEqualTo(GameTitle.CHESS);
    assertThat(GameTitle.valueOf("TICTACTOE")).isEqualTo(GameTitle.TICTACTOE);
    assertThat(GameTitle.valueOf("DOTSANDBOXES")).isEqualTo(GameTitle.DOTSANDBOXES);
  }
}
