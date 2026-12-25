package com.platform.tictactoe.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.common.room.RoomState;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The room a tic-tac-toe game is played in, deserialized from the tictactoe game service: the room
 * identity, its two occupants with their board symbols, and the game currently in progress.
 */
@Setter
@Getter
@NoArgsConstructor
public class TicTacToeGameRoom {

  /**
   * The identifier of the room.
   */
  private String gameRoomId;

  /**
   * The name of the room.
   */
  private String gameRoomName;

  /**
   * The title of the game played in the room.
   */
  private String gameTitle;

  /**
   * True while the room accepts players and tries.
   */
  private boolean active;

  /**
   * The game currently in progress in the room.
   */
  private TicTacToeGame game;

  /**
   * The id of the first user occupying the room.
   */
  private String firstUser;

  /**
   * The board symbol of the first user.
   */
  private String firstUserSymbol;

  /**
   * The id of the second user occupying the room.
   */
  private String secondUser;

  /**
   * The board symbol of the second user.
   */
  private String secondUserSymbol;

  /**
   * The authoritative lifecycle state of the room (GAME-13).
   */
  private RoomState roomState;

  /**
   * Whether the first user has marked themselves ready (persisted, GAME-13).
   */
  private boolean firstUserReady;

  /**
   * Whether the second user has marked themselves ready (persisted, GAME-13).
   */
  private boolean secondUserReady;

  /**
   * Constructs the room deserialized from the game service's JSON.
   *
   * @param gameRoomId the identifier of the room
   * @param gameRoomName the name of the room
   * @param gameTitle the title of the game played in the room
   * @param active true while the room accepts players and tries
   * @param game the game currently in progress in the room
   * @param firstUser the id of the first user occupying the room
   * @param firstUserSymbol the board symbol of the first user
   * @param secondUser the id of the second user occupying the room
   * @param secondUserSymbol the board symbol of the second user
   */
  @JsonCreator
  public TicTacToeGameRoom(
      @JsonProperty("gameRoomId") String gameRoomId,
      @JsonProperty("gameRoomName") String gameRoomName,
      @JsonProperty("gameTitle") String gameTitle,
      @JsonProperty("active") boolean active,
      @JsonProperty("game") TicTacToeGame game,
      @JsonProperty("firstUser") String firstUser,
      @JsonProperty("firstUserSymbol") String firstUserSymbol,
      @JsonProperty("secondUser") String secondUser,
      @JsonProperty("secondUserSymbol") String secondUserSymbol,
      @JsonProperty("roomState") RoomState roomState,
      @JsonProperty("firstUserReady") boolean firstUserReady,
      @JsonProperty("secondUserReady") boolean secondUserReady) {
    this.gameRoomId = gameRoomId;
    this.gameRoomName = gameRoomName;
    this.gameTitle = gameTitle;
    this.active = active;
    this.game = game;
    this.firstUser = firstUser;
    this.firstUserSymbol = firstUserSymbol;
    this.secondUser = secondUser;
    this.secondUserSymbol = secondUserSymbol;
    this.roomState = roomState;
    this.firstUserReady = firstUserReady;
    this.secondUserReady = secondUserReady;
  }
}
