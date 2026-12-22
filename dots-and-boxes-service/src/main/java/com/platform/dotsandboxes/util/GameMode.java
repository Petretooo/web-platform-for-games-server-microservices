package com.platform.dotsandboxes.util;

/**
 * The game modes of the platform: a game is played either against the service itself or against
 * another player in a room.
 */
public enum GameMode {

  /** A game played against another player in a room. */
  MULTIPLAYER,

  /** A game played without an opponent. */
  SINGLEPLAYER
}
