package com.platform.dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.common.room.RoomState;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/**
 * One room two players share: the board they play on, both players with their scores and the
 * player whose turn it is. Stored as a Neo4j node linked to the {@link Game} it is played on via
 * the {@code PLAYS_ON} relationship.
 */
@Node("GameRoom")
@Setter
@Getter
@NoArgsConstructor
public class GameRoom {

  /**
   * The unique id of the room.
   */
  @Id @JsonProperty private String gameRoomId;

  /**
   * The display name of the room.
   */
  @JsonProperty private String gameRoomName;

  /**
   * The title of the game played in the room.
   */
  @JsonProperty private String gameTitle;

  /**
   * Whether the room still accepts moves. Derived from {@link #roomState} (GAME-13).
   */
  @JsonProperty private boolean active;

  /**
   * The authoritative lifecycle state of the room (GAME-13): CREATED, WAITING, READY, RUNNING,
   * FINISHED, ABANDONED or EXPIRED. Persisted server-side; clients derive lobby state from it.
   */
  @JsonProperty private RoomState roomState = RoomState.CREATED;

  /** Whether the first player has marked themselves ready (persisted, GAME-13). */
  @JsonProperty private boolean firstUserReady;

  /** Whether the second player has marked themselves ready (persisted, GAME-13). */
  @JsonProperty private boolean secondUserReady;

  /**
   * The game the room is played on; hidden from the wire to keep the payload small.
   */
  @Relationship(type = "PLAYS_ON")
  @JsonIgnore
  private Game game;

  /**
   * The id of the player who created the room.
   */
  @JsonProperty private String firstUser;

  /**
   * The render symbol of the first player.
   */
  @JsonProperty private String firstUserSymbol;

  /**
   * The number of boxes the first player owns.
   */
  @JsonProperty private int firstUserScore;

  /**
   * The id of the player who joined the room second.
   */
  @JsonProperty private String secondUser;

  /**
   * The render symbol of the second player.
   */
  @JsonProperty private String secondUserSymbol;

  /**
   * The number of boxes the second player owns.
   */
  @JsonProperty private int secondUserScore;

  /**
   * The id of the player whose turn it is; null when unassigned (legacy rooms). Server-enforced
   * turn order: the first player starts once the room is full, completing a box keeps the turn
   * and a normal move passes it to the opponent.
   */
  @JsonProperty private String currentTurnUserId;

  /**
   * The optimistic-concurrency version of the room (GAME-12): bumped by every atomic claim, so a
   * move validated against a stale read loses the claim instead of overwriting a concurrent move.
   * Internal only - deliberately not part of the wire payload.
   */
  private long version;
}
