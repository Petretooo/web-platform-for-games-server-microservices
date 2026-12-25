package com.platform.tictactoe.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The lobby message clients send to join or ready up in a tic-tac-toe room: the sender identifies
 * itself, and the two slot fields carry the room's current occupants and their statuses.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LobbyDto {

  /**
   * The username of the client that sent the lobby message.
   */
  private String senderUsername;

  /**
   * The status the sender requests: JOIN to take a slot, READY to mark one ready.
   */
  private String senderStatus;

  /**
   * The username occupying the first lobby slot, if any.
   */
  private String firstUserUsername;

  /**
   * The username occupying the second lobby slot, if any.
   */
  private String secondUserUsername;

  /**
   * The status of the first lobby slot's occupant.
   */
  private String firstUserStatus;

  /**
   * The status of the second lobby slot's occupant.
   */
  private String secondUserStatus;
}
