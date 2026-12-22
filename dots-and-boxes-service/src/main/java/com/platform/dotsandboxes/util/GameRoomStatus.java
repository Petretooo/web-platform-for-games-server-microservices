package com.platform.dotsandboxes.util;

/**
 * The statuses a room message carries: a player joins, sends a message or leaves the room.
 */
public enum GameRoomStatus {

  /** A player joins the room. */
  JOIN,

  /** A plain message travels through the room. */
  MESSAGE,

  /** A player leaves the room. */
  LEAVE
}
