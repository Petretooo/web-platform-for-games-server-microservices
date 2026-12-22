package com.platform.dotsandboxes.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The state of one box of the board as it travels to the clients: who owns it and how it is
 * rendered.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BoxDetailsDto {

  /**
   * The name encoding the four corner dots of the box.
   */
  private String boxName;

  /**
   * Whether the box is still unowned (available) or already drawn by a player.
   */
  private boolean isBoxAvailable;

  /**
   * The render color of the box, derived from its owner.
   */
  private String boxColor;

  /**
   * The id of the player owning the box, null while the box is unowned.
   */
  private String userId;

  /**
   * The position of the box on the board.
   */
  private int orderBox;
}
