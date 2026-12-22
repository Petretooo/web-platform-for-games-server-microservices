package com.platform.dotsandboxes.multiplayer.util;

/**
 * The lifecycle status a multiplayer room message carries.
 */
public enum GameRoomStatus {

  /**
   * A player is joining the room.
   */
  JOIN,

  /**
   * The message carries a game action or discussion payload.
   */
  MESSAGE,

  /**
   * A player is leaving the room.
   */
  LEAVE
}
