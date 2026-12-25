package com.platform.dotsandboxes.dto;

import com.platform.common.room.RoomState;
import com.platform.dotsandboxes.model.Game;
import com.platform.dotsandboxes.model.GameRoom;

/**
 * The public dots-and-boxes game representation returned by the game
 * APIs (API-01). Immutable and built by an explicit mapper from the
 * persisted {@link Game}; the internal graph (boxes, players) is
 * never part of this shape.
 *
 * @param id the unique id of the game
 * @param winnerUsername the username of the winner; null while the game runs
 */
public record GameResponse(String id, String winnerUsername) {

  /**
   * The public game-room representation returned by the multiplayer
   * API (API-01). Immutable and built by an explicit mapper from the
   * persisted {@link GameRoom}; the embedded game is not part of this
   * shape (read the board via {@code /room/{roomId}}).
   *
   * @param gameRoomId the unique id of the room
   * @param gameRoomName the display name of the room
   * @param gameTitle the title of the game played in the room
   * @param active whether the room still accepts moves
   * @param firstUser the id of the player who created the room
   * @param firstUserSymbol the render symbol of the first player
   * @param firstUserScore the number of boxes the first player owns
   * @param secondUser the id of the player who joined second
   * @param secondUserSymbol the render symbol of the second player
   * @param secondUserScore the number of boxes the second player owns
   * @param currentTurnUserId the id of the player whose turn it is
   */
  public record GameRoomResponse(
      String gameRoomId,
      String gameRoomName,
      String gameTitle,
      boolean active,
      String firstUser,
      String firstUserSymbol,
      int firstUserScore,
      String secondUser,
      String secondUserSymbol,
      int secondUserScore,
      String currentTurnUserId,
      RoomState roomState,
      boolean firstUserReady,
      boolean secondUserReady) {}

  /**
   * Maps a persisted game to its public representation.
   *
   * @param game the persisted game to map
   * @return the public representation
   */
  public static GameResponse from(Game game) {

    return new GameResponse(game.getId(), game.getWinnerUsername());
  }

  /**
   * Maps a persisted room to its public representation.
   *
   * @param room the persisted room to map
   * @return the public representation
   */
  public static GameRoomResponse fromRoom(GameRoom room) {

    return new GameRoomResponse(
        room.getGameRoomId(),
        room.getGameRoomName(),
        room.getGameTitle(),
        room.isActive(),
        room.getFirstUser(),
        room.getFirstUserSymbol(),
        room.getFirstUserScore(),
        room.getSecondUser(),
        room.getSecondUserSymbol(),
        room.getSecondUserScore(),
        room.getCurrentTurnUserId(),
        room.getRoomState(),
        room.isFirstUserReady(),
        room.isSecondUserReady());
  }
}
