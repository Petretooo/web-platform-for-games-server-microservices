package com.platform.chat.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameRoomStatus}: the chat protocol defines exactly three status events,
 * and each must resolve from its name for the STOMP payloads.
 */
class GameRoomStatusTest {

  private static final String MESSAGE_STATUS_NAME = "MESSAGE";

  @Test
  void testStatusEventsAreJoinMessageAndLeave() {

    GameRoomStatus[] statusEvents = GameRoomStatus.values();

    assertThat(statusEvents)
        .containsExactly(GameRoomStatus.JOIN, GameRoomStatus.MESSAGE, GameRoomStatus.LEAVE);
  }

  @Test
  void testStatusEventResolvesFromItsName() {

    GameRoomStatus status = GameRoomStatus.valueOf(MESSAGE_STATUS_NAME);

    assertThat(status).isEqualTo(GameRoomStatus.MESSAGE);
  }
}
