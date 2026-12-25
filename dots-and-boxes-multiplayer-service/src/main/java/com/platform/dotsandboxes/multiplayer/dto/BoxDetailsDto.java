package com.platform.dotsandboxes.multiplayer.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The details of one box in a dots-and-boxes game: its name, availability, color, the user who
 * closed it and the order in which it was closed.
 */
@Setter
@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BoxDetailsDto {

  /**
   * The name identifying the box.
   */
  private String boxName;

  /**
   * True while the box is not yet closed by any user.
   */
  private boolean isBoxAvailable;

  /**
   * The color the box is drawn in once closed.
   */
  private String boxColor;

  /**
   * The id of the user who closed the box, while closed.
   */
  private String userId;

  /**
   * The order in which the box was closed within the game.
   */
  private int orderBox;
}
