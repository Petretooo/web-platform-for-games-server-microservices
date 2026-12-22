package com.platform.dotsandboxes.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The state of one edge of the board as it travels to the clients: which dots it connects, who
 * drew it and how it is rendered.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EdgeDetailsDto {

  /**
   * The dot the edge starts at, in the "A1" coordinate format.
   */
  private String fromDot;

  /**
   * The dot the edge ends at, in the "A1" coordinate format.
   */
  private String toDot;

  /**
   * Whether the edge is still undrawn (available) or already drawn by a player.
   */
  private boolean isEdgeAvailable;

  /**
   * The render color of the edge, derived from its owner.
   */
  private String edgeColor;

  /**
   * The id of the player who drew the edge, null while the edge is undrawn.
   */
  private String userId;

  /**
   * The render position of the edge on the board.
   */
  private int orderEdge;
}
