package com.platform.hangman.util;

/**
 * The way a hangman match is played: alone against the machine or together with another player.
 */
public enum GameMode {

  /** A match played together with a second player in a game room. */
  MULTIPLAYER,

  /** A match played alone by a single user. */
  SINGLEPLAYER
}
