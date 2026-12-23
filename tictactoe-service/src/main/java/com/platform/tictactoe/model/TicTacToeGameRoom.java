package com.platform.tictactoe.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
   * True while the room is open for play.
   */
  @Column @JsonProperty private boolean active;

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
