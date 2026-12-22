package com.platform.tictactoe.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.Data;

/**
 * The composite key of a {@link TicTacToeGameUser} join row: the game and the user it links.
 */
@Embeddable
@Data
public class TicTacToeGameUserId implements Serializable {

  /**
   * The serialization version id of the embeddable key.
   */
  private static final long serialVersionUID = 1L;

  /**
   * The id of the game the join row belongs to.
   */
  @Column(name = "game_id")
  @JsonProperty
  private String gameId;

  /**
   * The id of the user the join row belongs to.
   */
  private String userId;
}
