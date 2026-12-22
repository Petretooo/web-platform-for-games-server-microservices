package com.platform.dotsandboxes.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRoomStatus}: the enum carries the three room actions relayed over the
 * websocket.
 */
class GameRoomStatusTest {

  @Test
  void testEveryStatusIsPresent() {

    GameRoomStatus[] statuses = GameRoomStatus.values();

    assertThat(statuses)
        .containsExactly(GameRoomStatus.JOIN, GameRoomStatus.MESSAGE, GameRoomStatus.LEAVE);
  }

  @Test
  void testValueOfResolvesEveryStatusByItsName() {

    assertThat(GameRoomStatus.valueOf("JOIN")).isEqualTo(GameRoomStatus.JOIN);
    assertThat(GameRoomStatus.valueOf("MESSAGE")).isEqualTo(GameRoomStatus.MESSAGE);
    assertThat(GameRoomStatus.valueOf("LEAVE")).isEqualTo(GameRoomStatus.LEAVE);
  }
}
