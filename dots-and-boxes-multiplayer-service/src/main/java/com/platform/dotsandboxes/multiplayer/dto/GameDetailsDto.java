package com.platform.dotsandboxes.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The details of a dots-and-boxes game: its identity, winner, the boxes and edges played in it and
 * the board size.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class GameDetailsDto {

  /**
   * The identifier of the game.
   */
  private String gameId;

  /**
   * The username of the game's winner, once decided.
   */
  private String winnerUsername;

  /**
   * The details of the boxes in the game, in closing order.
   */
  private List<BoxDetailsDto> boxDetails;

  /**
   * The details of the edges in the game, in drawing order.
   */
  private List<EdgeDetailsDto> edges;

  /**
   * The size of the game board, in dots per side.
   */
  private int gameSize;
}
