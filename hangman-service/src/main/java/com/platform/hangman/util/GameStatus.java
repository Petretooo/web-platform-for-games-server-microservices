package com.platform.hangman.util;

/**
 * The lifecycle states of a hangman match, persisted on the game stats and used to record the
 * outcome of every finished match.
 */
public enum GameStatus {

  /** The match has started and is still running. */
  START,

  /** The match has ended without a recorded outcome. */
  END,

  /** The player solved the word. */
  WON,

  /** The player ran out of tries. */
  LOST,

  /** Both players ran out of tries at the same time. */
  DRAW
}
