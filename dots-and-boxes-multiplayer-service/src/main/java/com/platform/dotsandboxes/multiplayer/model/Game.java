package com.platform.dotsandboxes.multiplayer.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The game inside a room: its identifier and the winner username. The playing users are excluded
 * from the JSON wire contract.
 */
@Setter
@Getter
@NoArgsConstructor
public class Game {

  /**
   * The identifier of the game.
   */
  @JsonProperty private String id;

  /**
   * The username of the game's winner, once decided.
   */
  @JsonProperty private String winnerUsername;

  /**
   * The users playing the game; excluded from the JSON wire contract.
   */
  @JsonIgnore private Set<GameUser> users;
}
