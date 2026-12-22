package com.platform.dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * One square of a game board: named after its four corner dots, drawn by one player and rendered
 * at its position on the board. A box is a per-game Neo4j node hanging off the {@link Game} it
 * belongs to via the {@code HAS_BOX} relationship; its ownership state lives on the node itself,
 * replacing the old MySQL join row.
 */
@Node("Box")
@Setter
@Getter
@NoArgsConstructor
public class Box {

  /**
   * The unique id of the box.
   */
  @Id @JsonProperty private String boxId;

  /**
   * The name encoding the four corner dots of the box.
   */
  @JsonProperty private String boxName;

  /**
   * The position of the box on the board, in render order.
   */
  @JsonProperty private int orderBox;

  /**
   * Whether the box is still unowned (available) or already drawn by a player.
   */
  @JsonProperty private boolean isBoxAvailable;

  /**
   * The id of the player owning the box, null while the box is unowned.
   */
  @JsonProperty private String userId;
}
