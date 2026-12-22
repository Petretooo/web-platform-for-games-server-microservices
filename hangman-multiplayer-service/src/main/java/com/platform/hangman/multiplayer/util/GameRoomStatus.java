package com.platform.hangman.multiplayer.util;

/**
 * The status of a room message received over STOMP.
 */
public enum GameRoomStatus {

  /**
   * The sender joins the room.
   */
  JOIN,

  /**
   * The sender sends a game message.
   */
  MESSAGE,

  /**
   * The sender leaves the room.
   */
  LEAVE
}
