package com.platform.hangman.multiplayer.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameStatus}: the enum carries the five game statuses reported by the
 * hangman game service.
 */
class GameStatusTest {

  @Test
  void testEveryStatusIsPresent() {

    GameStatus[] statuses = GameStatus.values();

    assertThat(statuses)
        .containsExactly(
            GameStatus.START, GameStatus.END, GameStatus.WON, GameStatus.LOST, GameStatus.DRAW);
  }

  @Test
  void testValueOfResolvesEveryStatusByItsName() {

    assertThat(GameStatus.valueOf("START")).isEqualTo(GameStatus.START);
    assertThat(GameStatus.valueOf("END")).isEqualTo(GameStatus.END);
    assertThat(GameStatus.valueOf("WON")).isEqualTo(GameStatus.WON);
    assertThat(GameStatus.valueOf("LOST")).isEqualTo(GameStatus.LOST);
    assertThat(GameStatus.valueOf("DRAW")).isEqualTo(GameStatus.DRAW);
  }
}
