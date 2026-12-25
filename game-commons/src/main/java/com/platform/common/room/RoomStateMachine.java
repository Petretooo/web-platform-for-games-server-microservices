package com.platform.common.room;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The guarded transition table for {@link RoomState} (GAME-13). Every room-state change in the
 * platform goes through {@link #transition(RoomState, RoomState)} so an illegal event is rejected
 * instead of silently corrupting the room. Terminal states ({@code FINISHED}, {@code ABANDONED},
 * {@code EXPIRED}) have no outgoing transitions.
 */
public final class RoomStateMachine {

  private static final Map<RoomState, Set<RoomState>> TRANSITIONS =
      Map.of(
          RoomState.CREATED,
          Set.of(RoomState.WAITING, RoomState.EXPIRED),
          RoomState.WAITING,
          Set.of(RoomState.READY, RoomState.RUNNING, RoomState.FINISHED, RoomState.EXPIRED),
          RoomState.READY,
          Set.of(RoomState.RUNNING, RoomState.WAITING, RoomState.FINISHED),
          RoomState.RUNNING,
          Set.of(RoomState.FINISHED, RoomState.ABANDONED),
          RoomState.FINISHED,
          Set.of(),
          RoomState.ABANDONED,
          Set.of(),
          RoomState.EXPIRED,
          Set.of());

  private RoomStateMachine() {}

  /**
   * Whether the room may move from {@code from} to {@code to}.
   *
   * @param from the current state
   * @param to the requested state
   * @return true when the transition is in the table
   */
  public static boolean canTransition(RoomState from, RoomState to) {

    return from != null && to != null && TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
  }

  /**
   * Validates a transition and returns the target state.
   *
   * @param from the current state
   * @param to the requested state
   * @return the target state, when the transition is legal
   * @throws IllegalStateException when the transition is not in the table
   */
  public static RoomState transition(RoomState from, RoomState to) {

    if (!canTransition(from, to)) {
      throw new IllegalStateException("Illegal room state transition: " + from + " -> " + to);
    }
    return to;
  }

  /**
   * Whether the state is terminal: no further transitions are possible.
   *
   * @param state the state to check
   * @return true for {@code FINISHED}, {@code ABANDONED} and {@code EXPIRED}
   */
  public static boolean isTerminal(RoomState state) {

    return state == RoomState.FINISHED
        || state == RoomState.ABANDONED
        || state == RoomState.EXPIRED;
  }

  /**
   * Whether the room still accepts players or moves in this state. Mirrors the legacy
   * {@code active} flag: active exactly while the room is not terminal.
   *
   * @param state the state to check
   * @return true for {@code CREATED}, {@code WAITING}, {@code READY} and {@code RUNNING}
   */
  public static boolean isActive(RoomState state) {

    return state != null && !isTerminal(state);
  }

  /**
   * The set of states a room may enter from {@code from}.
   *
   * @param from the current state
   * @return the legal target states (empty for terminal states)
   */
  public static Set<RoomState> allowedTargets(RoomState from) {

    Set<RoomState> targets = TRANSITIONS.getOrDefault(from, Set.of());
    return targets.isEmpty() ? Set.of() : EnumSet.copyOf(targets);
  }

  /**
   * The state of a room whose persisted state is missing (legacy rows created before GAME-13):
   * such rooms are treated as freshly created.
   *
   * @param state the persisted state, possibly null
   * @return the state, or {@link RoomState#CREATED} when null
   */
  public static RoomState stateOrCreated(RoomState state) {

    return state == null ? RoomState.CREATED : state;
  }

  /**
   * Moves a room to {@code to} when it is not already there, validating the transition through
   * {@link #transition(RoomState, RoomState)}; a no-op when the room is already in {@code to}.
   *
   * @param from the current state (null counts as {@link RoomState#CREATED})
   * @param to the requested state
   * @return the resulting state
   * @throws IllegalStateException when the transition is not in the table
   */
  public static RoomState moveTo(RoomState from, RoomState to) {

    RoomState current = stateOrCreated(from);
    return current == to ? current : transition(current, to);
  }
}
