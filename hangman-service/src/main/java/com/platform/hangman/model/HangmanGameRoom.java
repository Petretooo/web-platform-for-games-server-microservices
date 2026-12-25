package com.platform.hangman.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.platform.common.room.RoomState;
import com.platform.hangman.dto.User;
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
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.GenericGenerator;

/**
 * A multiplayer hangman room: a named lobby that holds at most two players, each with their own
 * game against the room's secret word.
 */
@Entity
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class HangmanGameRoom {

  /** The database identifier of the room, generated as a UUID. */
  @Id
  @GeneratedValue(generator = "UUID")
  @GenericGenerator(name = "UUID", strategy = "org.hibernate.id.UUIDGenerator")
  @Column
  @JsonProperty
  private String gameRoomId;

  /** The display name of the room shown in the lobby. */
  @Column @JsonProperty private String gameRoomName;

  /** The title of the game played in this room. */
  @Column @JsonProperty private String gameTitle;

  /** Whether the room is still open for players. Derived from {@link #roomState} (GAME-13). */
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
   * The authoritative room version (GAME-14): bumped by every accepted try. Clients send the
   * version they played against as {@code expectedVersion}; a stale value is rejected with the
   * current snapshot so the client can resync instead of double-applying a try.
   */
  @Column(nullable = false)
  @JsonProperty
  private long version;

  /**
   * The secret word of the room. Never serialized to clients (P0 fix): it used to leak via every
   * room payload; win/lose evaluation is server-side only.
   */
  @Column @JsonProperty private String word;

  /**
   * The game of the first player, created lazily when the player joins. Persisted and merged
   * with the room, but never removed through it: {@code deleteRoom} deletes the games
   * explicitly (CODE-04).
   */
  @OneToOne(
      fetch = FetchType.EAGER,
      optional = false,
      cascade = {CascadeType.PERSIST, CascadeType.MERGE})
  @JoinColumn(name = "first_user_game", referencedColumnName = "game_id")
  @JsonIgnore
  private HangmanGame firstUserGame;

  /**
   * The game of the second player, created lazily when the player joins. Persisted and merged
   * with the room, but never removed through it: {@code deleteRoom} deletes the games
   * explicitly (CODE-04).
   */
  @OneToOne(
      fetch = FetchType.EAGER,
      optional = false,
      cascade = {CascadeType.PERSIST, CascadeType.MERGE})
  @JoinColumn(name = "second_user_game", referencedColumnName = "game_id")
  @JsonIgnore
  private HangmanGame secondUserGame;

  /** The id of the first player, set when the player joins. */
  @Column(name = "first_user_id")
  @JsonIgnore
  private String firstUserId;

  /** The id of the second player, set when the player joins. */
  @Column(name = "second_user_id")
  @JsonIgnore
  private String secondUserId;

  /** The first player, resolved from the user service; not persisted. */
  private transient User firstUser;

  /** The second player, resolved from the user service; not persisted. */
  private transient User secondUser;
}
