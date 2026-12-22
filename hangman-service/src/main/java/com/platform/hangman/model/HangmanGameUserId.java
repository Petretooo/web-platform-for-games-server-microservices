package com.platform.hangman.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.Data;

/**
 * The composite key of {@link HangmanGameUser}: the id of the game and the id of the user.
 */
@Embeddable
@Data
public class HangmanGameUserId implements Serializable {

  private static final long serialVersionUID = 1L;

  /** The id of the game this membership belongs to. */
  @Column(name = "game_id")
  @JsonProperty
  private String gameId;

  /** The id of the user this membership belongs to. */
  private String userId;
}
