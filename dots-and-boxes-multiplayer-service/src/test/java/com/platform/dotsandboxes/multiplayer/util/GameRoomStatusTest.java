package com.platform.dotsandboxes.multiplayer.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRoomStatus}: the lifecycle enum carries the three room statuses and
 * round-trips by name.
 */
class GameRoomStatusTest {

  @Test
  void testTheEnumCarriesTheThreeRoomStatuses() {

    GameRoomStatus[] statuses = GameRoomStatus.values();

    assertThat(statuses)
        .containsExactly(GameRoomStatus.JOIN, GameRoomStatus.MESSAGE, GameRoomStatus.LEAVE);
  }

  @Test
  void testValueOfRoundTripsTheStatusNames() {

    assertThat(GameRoomStatus.valueOf("JOIN")).isEqualTo(GameRoomStatus.JOIN);
    assertThat(GameRoomStatus.valueOf("MESSAGE")).isEqualTo(GameRoomStatus.MESSAGE);
    assertThat(GameRoomStatus.valueOf("LEAVE")).isEqualTo(GameRoomStatus.LEAVE);
  }
}
