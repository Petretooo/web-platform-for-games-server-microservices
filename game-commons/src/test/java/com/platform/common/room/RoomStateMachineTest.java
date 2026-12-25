package com.platform.common.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Transition-table tests for the authoritative room state machine (GAME-13). */
class RoomStateMachineTest {

  @Test
  void testLegalTransitionsAreAccepted() {

    assertThat(RoomStateMachine.transition(RoomState.CREATED, RoomState.WAITING))
        .isEqualTo(RoomState.WAITING);
    assertThat(RoomStateMachine.transition(RoomState.WAITING, RoomState.READY))
        .isEqualTo(RoomState.READY);
    assertThat(RoomStateMachine.transition(RoomState.READY, RoomState.RUNNING))
        .isEqualTo(RoomState.RUNNING);
    assertThat(RoomStateMachine.transition(RoomState.WAITING, RoomState.RUNNING))
        .isEqualTo(RoomState.RUNNING);
    assertThat(RoomStateMachine.transition(RoomState.RUNNING, RoomState.FINISHED))
        .isEqualTo(RoomState.FINISHED);
    assertThat(RoomStateMachine.transition(RoomState.RUNNING, RoomState.ABANDONED))
        .isEqualTo(RoomState.ABANDONED);
    assertThat(RoomStateMachine.transition(RoomState.WAITING, RoomState.EXPIRED))
        .isEqualTo(RoomState.EXPIRED);
    assertThat(RoomStateMachine.transition(RoomState.READY, RoomState.WAITING))
        .isEqualTo(RoomState.WAITING);
  }

  @Test
  void testIllegalTransitionsAreRejected() {

    assertThatThrownBy(() -> RoomStateMachine.transition(RoomState.CREATED, RoomState.RUNNING))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> RoomStateMachine.transition(RoomState.CREATED, RoomState.READY))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> RoomStateMachine.transition(RoomState.RUNNING, RoomState.WAITING))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> RoomStateMachine.transition(RoomState.RUNNING, RoomState.READY))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> RoomStateMachine.transition(RoomState.WAITING, RoomState.WAITING))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> RoomStateMachine.transition(RoomState.READY, RoomState.EXPIRED))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void testTerminalStatesHaveNoOutgoingTransitions() {

    for (RoomState terminal :
        new RoomState[] {RoomState.FINISHED, RoomState.ABANDONED, RoomState.EXPIRED}) {
      assertThat(RoomStateMachine.isTerminal(terminal)).isTrue();
      assertThat(RoomStateMachine.allowedTargets(terminal)).isEmpty();
      for (RoomState target : RoomState.values()) {
        assertThat(RoomStateMachine.canTransition(terminal, target)).isFalse();
      }
    }
  }

  @Test
  void testActiveMirrorsNonTerminalStates() {

    assertThat(RoomStateMachine.isActive(RoomState.CREATED)).isTrue();
    assertThat(RoomStateMachine.isActive(RoomState.WAITING)).isTrue();
    assertThat(RoomStateMachine.isActive(RoomState.READY)).isTrue();
    assertThat(RoomStateMachine.isActive(RoomState.RUNNING)).isTrue();
    assertThat(RoomStateMachine.isActive(RoomState.FINISHED)).isFalse();
    assertThat(RoomStateMachine.isActive(RoomState.ABANDONED)).isFalse();
    assertThat(RoomStateMachine.isActive(RoomState.EXPIRED)).isFalse();
    assertThat(RoomStateMachine.isActive(null)).isFalse();
  }

  @Test
  void testMoveToIsIdempotentAndNullCountsAsCreated() {

    assertThat(RoomStateMachine.moveTo(RoomState.WAITING, RoomState.WAITING))
        .isEqualTo(RoomState.WAITING);
    assertThat(RoomStateMachine.moveTo(null, RoomState.WAITING)).isEqualTo(RoomState.WAITING);
    assertThat(RoomStateMachine.stateOrCreated(null)).isEqualTo(RoomState.CREATED);
    assertThatThrownBy(() -> RoomStateMachine.moveTo(null, RoomState.RUNNING))
        .isInstanceOf(IllegalStateException.class);
  }
}
