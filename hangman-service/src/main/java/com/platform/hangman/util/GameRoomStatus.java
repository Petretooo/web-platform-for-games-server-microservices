package com.platform.hangman.util;

/**
 * The kinds of messages a player sends to a game room over the relay channel.
 */
public enum GameRoomStatus {

  /** The player announces that they joined the room. */
  JOIN,

  /** The player sends a game action (a letter try). */
  MESSAGE,

  /** The player announces that they left the room. */
  LEAVE
}
