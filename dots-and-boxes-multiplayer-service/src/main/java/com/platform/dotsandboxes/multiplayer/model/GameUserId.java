package com.platform.dotsandboxes.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.Getter;
import lombok.Setter;

/**
 * The composite key pairing a user with the dots-and-boxes game they play.
 */
@Setter
@Getter
public class GameUserId implements Serializable {

  /**
   * Serial version UID of the composite key.
   */
  private static final long serialVersionUID = 1L;

  /**
   * The identifier of the game.
   */
  @JsonProperty private String gameId;

  /**
   * The identifier of the user.
   */
  private String userId;
}
