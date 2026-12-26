package com.platform.tictactoe.dto;

import com.platform.common.room.RoomState;
import com.platform.tictactoe.model.TicTacToeGame;
import com.platform.tictactoe.model.TicTacToeGameRoom;

/**
 * The public tic-tac-toe game representation returned by the game
 * APIs (API-01). Immutable and built by an explicit mapper from the
 * persisted {@link TicTacToeGame}; the membership join rows are
 * never part of this shape.
 *
 * @param id the database identifier of the game
 * @param winnerUsername the username of the winner; null while undecided
 * @param board the authoritative board of nine cells ('.' = empty)
 * @param gameVersion the authoritative game version (GAME-14); clients adopt it on
 *     resync and reject older snapshots and broadcasts (RT-03)
 */
public record TicTacToeGameResponse(
    String id, String winnerUsername, String board, long gameVersion) {

  /**
   * The public game-room representation returned by the multiplayer
   * API (API-01). Immutable and built by an explicit mapper from the
   * persisted {@link TicTacToeGameRoom}; the embedded game is not
   * part of this shape (read it via {@code /room/{roomId}}).
   *
   * @param gameRoomId the database identifier of the room
   * @param gameRoomName the display name of the room
   * @param gameTitle the title of the game played in the room
   * @param active true while the room is open for play
   * @param firstUser the user taking the first slot; null while free
   * @param firstUserSymbol the symbol of the first player
   * @param secondUser the user taking the second slot; null while free
   * @param secondUserSymbol the symbol of the second player
   */
  public record TicTacToeGameRoomResponse(
      String gameRoomId,
      String gameRoomName,
      String gameTitle,
      boolean active,
      String firstUser,
      String firstUserSymbol,
      String secondUser,
      String secondUserSymbol,
      RoomState roomState,
      boolean firstUserReady,
      boolean secondUserReady) {}

  /**
   * Maps a persisted game to its public representation.
   *
   * @param game the persisted game to map
   * @return the public representation
   */
  public static TicTacToeGameResponse from(TicTacToeGame game) {

    return new TicTacToeGameResponse(
        game.getId(), game.getWinnerUsername(), game.getBoard(), game.getVersion());
  }

  /**
   * Maps a persisted room to its public representation.
   *
   * @param room the persisted room to map
   * @return the public representation
   */
  public static TicTacToeGameRoomResponse fromRoom(TicTacToeGameRoom room) {

    return new TicTacToeGameRoomResponse(
        room.getGameRoomId(),
        room.getGameRoomName(),
        room.getGameTitle(),
        room.isActive(),
        room.getFirstUser(),
        room.getFirstUserSymbol(),
        room.getSecondUser(),
        room.getSecondUserSymbol(),
        room.getRoomState(),
        room.isFirstUserReady(),
        room.isSecondUserReady());
  }
}
