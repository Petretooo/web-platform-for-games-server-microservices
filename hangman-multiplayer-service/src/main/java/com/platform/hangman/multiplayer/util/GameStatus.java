package com.platform.hangman.multiplayer.util;

/**
 * The status of a hangman game as reported by the hangman game service.
 */
public enum GameStatus {

  /**
   * The game has started and accepts tries.
   */
  START,

  /**
   * The game has ended.
   */
  END,

  /**
   * The game was won.
   */
  WON,

  /**
   * The game was lost.
   */
  LOST,

  /**
   * The game ended in a draw.
   */
  DRAW
}
