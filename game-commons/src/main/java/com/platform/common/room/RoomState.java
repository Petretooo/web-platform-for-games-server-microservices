package com.platform.common.room;

/**
 * The authoritative lifecycle state of a game room (GAME-13). The server owns this state: it is
 * persisted on the room and every client derives lobby state from server broadcasts, never from
 * client-supplied flags. The legal moves between states are defined by {@link RoomStateMachine}.
 */
public enum RoomState {

  /** The room was created but no player has joined yet. */
  CREATED,

  /** At least one player is seated, but the room is not ready to start. */
  WAITING,

  /** Both players are seated and both have marked themselves ready (persisted). */
  READY,

  /** At least one move has been accepted; the game is in progress. */
  RUNNING,

  /** The game was decided (win or draw) and the room is closed. Terminal. */
  FINISHED,

  /** A player left while the game was running. Terminal. */
  ABANDONED,

  /** The room was left empty before the game started. Terminal. */
  EXPIRED
}
