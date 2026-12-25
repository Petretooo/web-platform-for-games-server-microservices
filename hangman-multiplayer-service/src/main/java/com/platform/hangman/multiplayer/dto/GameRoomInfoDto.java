package com.platform.hangman.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.common.room.RoomState;
import com.platform.hangman.multiplayer.util.GameStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The room state of a hangman game as reported by the hangman game service: the room identity,
 * the played word, its two occupants and the game's status.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class GameRoomInfoDto {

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
   * The word being played in the game.
   */
  private String word;

  /**
   * The first user occupying the room.
   */
  private RoomUserDto firstUser;

  /**
   * The second user occupying the room.
   */
  private RoomUserDto secondUser;

  /**
   * The id of the winner, when the game is decided.
   */
  private String winnerId;

  /**
   * The id of the loser, when the game is decided.
   */
  private String loserId;

  /**
   * The status of the game.
   */
  private GameStatus gameStatus;

  /**
   * The authoritative lifecycle state of the room (GAME-13).
   */
  private RoomState roomState;

  /**
   * Whether the first player has marked themselves ready (persisted, GAME-13).
   */
  private boolean firstUserReady;

  /**
   * Whether the second player has marked themselves ready (persisted, GAME-13).
   */
  private boolean secondUserReady;

  /** GAME-14: the authoritative room version; clients send it back as expectedVersion on the next try. */
  private long gameVersion;

  /**
   * Constructs the room state over the values deserialized from the game service.
   *
   * @param gameRoomId the identifier of the room
   * @param gameRoomName the name of the room
   * @param gameTitle the title of the game played in the room
   * @param word the word being played in the game
   * @param firstUser the first user occupying the room
   * @param secondUser the second user occupying the room
   * @param winnerId the id of the winner, when the game is decided
   * @param loserId the id of the loser, when the game is decided
   * @param gameStatus the status of the game
   */
  @JsonCreator
  public GameRoomInfoDto(
      @JsonProperty("gameRoomId") String gameRoomId,
      @JsonProperty("gameRoomName") String gameRoomName,
      @JsonProperty("gameTitle") String gameTitle,
      @JsonProperty("word") String word,
      @JsonProperty("firstUser") RoomUserDto firstUser,
      @JsonProperty("secondUser") RoomUserDto secondUser,
      @JsonProperty("winnerId") String winnerId,
      @JsonProperty("loserId") String loserId,
      @JsonProperty("gameStatus") GameStatus gameStatus,
      @JsonProperty("roomState") RoomState roomState,
      @JsonProperty("firstUserReady") boolean firstUserReady,
      @JsonProperty("secondUserReady") boolean secondUserReady,
      @JsonProperty("gameVersion") long gameVersion) {

    this.gameRoomId = gameRoomId;
    this.gameRoomName = gameRoomName;
    this.gameTitle = gameTitle;
    this.word = word;
    this.firstUser = firstUser;
    this.secondUser = secondUser;
    this.winnerId = winnerId;
    this.loserId = loserId;
    this.gameStatus = gameStatus;
    this.roomState = roomState;
    this.firstUserReady = firstUserReady;
    this.secondUserReady = secondUserReady;
    this.gameVersion = gameVersion;
  }
}
