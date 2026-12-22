package com.platform.aggregation.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameMode}: the pipeline defines exactly two game modes, and each must
 * resolve from its name for the record wire payloads.
 */
class GameModeTest {

  private static final String SINGLEPLAYER_NAME = "SINGLEPLAYER";

  @Test
  void testModesAreMultiplayerAndSingleplayer() {

    GameMode[] modes = GameMode.values();

    assertThat(modes).containsExactly(GameMode.MULTIPLAYER, GameMode.SINGLEPLAYER);
  }

  @Test
  void testModeResolvesFromItsName() {

    GameMode mode = GameMode.valueOf(SINGLEPLAYER_NAME);

    assertThat(mode).isEqualTo(GameMode.SINGLEPLAYER);
  }
}
