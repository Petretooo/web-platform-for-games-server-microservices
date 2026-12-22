package com.platform.dotsandboxes.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameMode}: the enum carries the two play modes of the platform.
 */
class GameModeTest {

  @Test
  void testEveryModeIsPresent() {

    GameMode[] modes = GameMode.values();

    assertThat(modes).containsExactly(GameMode.MULTIPLAYER, GameMode.SINGLEPLAYER);
  }

  @Test
  void testValueOfResolvesEveryModeByItsName() {

    assertThat(GameMode.valueOf("MULTIPLAYER")).isEqualTo(GameMode.MULTIPLAYER);
    assertThat(GameMode.valueOf("SINGLEPLAYER")).isEqualTo(GameMode.SINGLEPLAYER);
  }
}
