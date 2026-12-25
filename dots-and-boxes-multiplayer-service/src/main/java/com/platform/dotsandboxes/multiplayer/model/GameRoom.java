package com.platform.dotsandboxes.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.common.room.RoomState;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The room a dots-and-boxes game is played in, deserialized from the dots-and-boxes game service:
 * the room identity, its two occupants with their board symbols, and the game currently in
 * progress.
 */
@Setter
@Getter
@NoArgsConstructor
public class GameRoom {

  /**
   * The identifier of the room.
   */
  @JsonProperty private String gameRoomId;

  /**
   * The name of the room.
   */
  @JsonProperty private String gameRoomName;

  /**
   * The title of the game played in the room.
   */
  @JsonProperty private String gameTitle;

  /**
   * True while the room accepts players and tries.
   */
  @JsonProperty private boolean active;

  /**
   * The game currently in progress in the room; excluded from the JSON wire contract.
   */
  @JsonIgnore private Game game;

  /**
   * The id of the first user occupying the room.
   */
  @JsonProperty private String firstUser;

  /**
   * The board symbol of the first user.
   */
  @JsonProperty private String firstUserSymbol;

  /**
   * The id of the second user occupying the room.
   */
  @JsonProperty private String secondUser;

  /**
   * The board symbol of the second user.
   */
  @JsonProperty private String secondUserSymbol;

  /**
   * The authoritative lifecycle state of the room (GAME-13).
   */
  @JsonProperty private RoomState roomState;

  /**
   * Whether the first user has marked themselves ready (persisted, GAME-13).
   */
  @JsonProperty private boolean firstUserReady;

  /**
   * Whether the second user has marked themselves ready (persisted, GAME-13).
   */
  @JsonProperty private boolean secondUserReady;
}
