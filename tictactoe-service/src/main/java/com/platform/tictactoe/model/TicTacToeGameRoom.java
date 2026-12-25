package com.platform.tictactoe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.common.room.RoomState;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * One tic-tac-toe game room holding its game and up to two players. The game relation is never
 * serialized: room clients relay the room, and the game is re-read server-side on every move.
 */
@Entity
@Table(name = "tictactoe_game_room")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class TicTacToeGameRoom {

  /**
   * The id of the room.
   */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  @JsonProperty
  private String gameRoomId;

  /**
   * The display name of the room.
   */
  @Column @JsonProperty private String gameRoomName;

  /**
   * The title of the game played in the room.
   */
  @Column @JsonProperty private String gameTitle;

  /**
   * True while the room is open for play. Derived from {@link #roomState} (GAME-13).
   */
  @Column @JsonProperty private boolean active;

  /**
   * The authoritative lifecycle state of the room (GAME-13): CREATED, WAITING, READY, RUNNING,
   * FINISHED, ABANDONED or EXPIRED. Persisted server-side; clients derive lobby state from it.
   */
  @Enumerated(EnumType.STRING)
  @Column(name = "room_state")
  @JsonProperty
  private RoomState roomState = RoomState.CREATED;

  /** Whether the first player has marked themselves ready (persisted, GAME-13). */
  @Column(name = "first_user_ready")
  @JsonProperty
  private boolean firstUserReady;

  /** Whether the second player has marked themselves ready (persisted, GAME-13). */
  @Column(name = "second_user_ready")
  @JsonProperty
  private boolean secondUserReady;

  /**
   * The game played in the room; never serialized.
   */
  // Persisted and merged with the room, but never removed through it: deleteRoom deletes
  // the game explicitly (CODE-04).
  @OneToOne(
      fetch = FetchType.EAGER,
      optional = false,
      cascade = {CascadeType.PERSIST, CascadeType.MERGE})
  @JoinColumn(name = "game_id", referencedColumnName = "game_id")
  @JsonIgnore
  private TicTacToeGame game;

  /**
   * The user taking the first slot; null while the slot is free.
   */
  @Column(name = "first_user_id")
  @JsonProperty
  private String firstUser;

  /**
   * The symbol of the first player.
   */
  @Column @JsonProperty private String firstUserSymbol;

  /**
   * The user taking the second slot; null while the slot is free.
   */
  @Column(name = "second_user_id")
  @JsonProperty
  private String secondUser;

  /**
   * The symbol of the second player.
   */
  @Column @JsonProperty private String secondUserSymbol;
}
