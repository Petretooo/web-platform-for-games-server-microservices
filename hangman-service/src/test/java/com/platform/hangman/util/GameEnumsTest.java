package com.platform.hangman.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for the hangman enums: every enum carries exactly its declared constants and resolves
 * each constant by name.
 */
class GameEnumsTest {

  private static final String MULTIPLAYER = "MULTIPLAYER";

  private static final String SINGLEPLAYER = "SINGLEPLAYER";

  private static final String JOIN = "JOIN";

  private static final String MESSAGE = "MESSAGE";

  private static final String LEAVE = "LEAVE";

  private static final String HANGMAN = "HANGMAN";

  private static final String CHESS = "CHESS";

  private static final String TICTACTOE = "TICTACTOE";

  private static final String START = "START";

  private static final String END = "END";

  private static final String WON = "WON";

  private static final String LOST = "LOST";

  private static final String DRAW = "DRAW";

  @Test
  void shouldCarryEveryGameMode() {

    GameMode[] modes = GameMode.values();

    assertArrayEquals(new GameMode[] {GameMode.MULTIPLAYER, GameMode.SINGLEPLAYER}, modes);
    assertEquals(GameMode.MULTIPLAYER, GameMode.valueOf(MULTIPLAYER));
    assertEquals(GameMode.SINGLEPLAYER, GameMode.valueOf(SINGLEPLAYER));
  }

  @Test
  void shouldCarryEveryGameRoomStatus() {

    GameRoomStatus[] statuses = GameRoomStatus.values();

    assertArrayEquals(
        new GameRoomStatus[] {GameRoomStatus.JOIN, GameRoomStatus.MESSAGE, GameRoomStatus.LEAVE},
        statuses);
    assertEquals(GameRoomStatus.JOIN, GameRoomStatus.valueOf(JOIN));
    assertEquals(GameRoomStatus.MESSAGE, GameRoomStatus.valueOf(MESSAGE));
    assertEquals(GameRoomStatus.LEAVE, GameRoomStatus.valueOf(LEAVE));
  }

  @Test
  void shouldCarryEveryGameTitle() {

    GameTitle[] titles = GameTitle.values();

    assertArrayEquals(
        new GameTitle[] {GameTitle.HANGMAN, GameTitle.CHESS, GameTitle.TICTACTOE}, titles);
    assertEquals(GameTitle.HANGMAN, GameTitle.valueOf(HANGMAN));
    assertEquals(GameTitle.CHESS, GameTitle.valueOf(CHESS));
    assertEquals(GameTitle.TICTACTOE, GameTitle.valueOf(TICTACTOE));
  }

  @Test
  void shouldCarryEveryGameStatus() {

    GameStatus[] statuses = GameStatus.values();

    assertArrayEquals(
        new GameStatus[] {
          GameStatus.START, GameStatus.END, GameStatus.WON, GameStatus.LOST, GameStatus.DRAW
        },
        statuses);
    assertEquals(GameStatus.START, GameStatus.valueOf(START));
    assertEquals(GameStatus.END, GameStatus.valueOf(END));
    assertEquals(GameStatus.WON, GameStatus.valueOf(WON));
    assertEquals(GameStatus.LOST, GameStatus.valueOf(LOST));
    assertEquals(GameStatus.DRAW, GameStatus.valueOf(DRAW));
  }
}
