package com.platform.hangman.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

/**
 * The state of a game lobby broadcast to its clients: the sender of the latest message and the
 * usernames and statuses of the room's two slots.
 */
@Setter
@Getter
@JsonIgnoreProperties(ignoreUnknown = true)
public class LobbyDto {

  /**
   * The username of the message's sender.
   */
  private String senderUsername;

  /**
   * The status the sender requests (JOIN or READY).
   */
  private String senderStatus;

  /**
   * The username occupying the first slot, if any.
   */
  private String firstUserUsername;

  /**
   * The username occupying the second slot, if any.
   */
  private String secondUserUsername;

  /**
   * The status of the first slot's occupant.
   */
  private String firstUserStatus;

  /**
   * The status of the second slot's occupant.
   */
  private String secondUserStatus;
}
