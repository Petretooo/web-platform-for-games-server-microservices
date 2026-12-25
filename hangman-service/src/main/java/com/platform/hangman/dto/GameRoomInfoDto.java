package com.platform.hangman.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.platform.common.room.RoomState;
import com.platform.hangman.util.GameStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The full state of a multiplayer room sent to the players over the relay channel: lobby identity,
 * both players, and the recorded outcome of the match.
 *
 * <p>The room's secret word is {@code @JsonIgnore}-d (P0 fix, preserved): it must never reach the
 * clients; win/lose evaluation happens server-side only. The winner/loser/status fields are part of
 * the wire contract and serialize as {@code null} until the match ends.
 */
@Setter
@Getter
@NoArgsConstructor
public class GameRoomInfoDto {

  /** The database identifier of the room. */
  private String gameRoomId;

  /** The display name of the room. */
  private String gameRoomName;

  /** The title of the game played in the room. */
  private String gameTitle;

  /**
   * The secret word of the room. Never serialized to clients or relays (P0 fix): it used to leak via
   * every room payload; win/lose evaluation is server-side only.
   */
  @JsonIgnore private String word;

  /** The first player of the room. */
  private RoomUserDto firstUser;

  /** The second player of the room. */
  private RoomUserDto secondUser;

  /** The id of the winner, set when the match ends. */
  private String winnerId;

  /** The id of the loser, set when the match ends. */
  private String loserId;

  /** The outcome status of the match, set when the match ends. */
  private GameStatus gameStatus;

  /** The authoritative lifecycle state of the room (GAME-13). */
  private RoomState roomState;

  /** Whether the first player has marked themselves ready (persisted, GAME-13). */
  private boolean firstUserReady;

  /** Whether the second player has marked themselves ready (persisted, GAME-13). */
  private boolean secondUserReady;

  /** GAME-14: the authoritative room version; clients send it back as expectedVersion on the next try. */
  private long gameVersion;
}
