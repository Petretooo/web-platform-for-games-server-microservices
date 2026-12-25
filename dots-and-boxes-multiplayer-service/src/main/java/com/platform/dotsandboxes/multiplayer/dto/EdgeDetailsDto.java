package com.platform.dotsandboxes.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The details of one edge in a dots-and-boxes game: its two endpoint dots, availability, color,
 * the user who drew it and the order in which it was drawn.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class EdgeDetailsDto {

  /**
   * The id of the dot the edge starts at.
   */
  private String fromDot;

  /**
   * The id of the dot the edge ends at.
   */
  private String toDot;

  /**
   * True while the edge is not yet drawn by any user.
   */
  private boolean isEdgeAvailable;

  /**
   * The color the edge is drawn in once taken.
   */
  private String edgeColor;

  /**
   * The id of the user who drew the edge, while taken.
   */
  private String userId;

  /**
   * The order in which the edge was drawn within the game.
   */
  private int orderEdge;
}
