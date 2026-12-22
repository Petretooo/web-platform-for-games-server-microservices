package com.platform.dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

/**
 * One edge of the dots-and-boxes board: the segment connecting two dots, drawn by one player and
 * rendered at its position on the board. Stored as a per-game Neo4j node wired into the board
 * graph — it bounds one {@link Box} ({@code BOUNDS}) and connects its two {@link Dot} corners
 * ({@code FROM} and {@code TO}). The entity never travels on the wire — edges are mapped to their
 * client DTO — so it carries no hateoas surface of its own.
 */
@Node("Edge")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Edge {

  /**
   * The unique id of the edge.
   */
  @Id @JsonProperty String edgeId;

  /**
   * The box the edge bounds.
   */
  @Relationship(type = "BOUNDS")
  private Box box;

  /**
   * The dot the edge starts at.
   */
  @Relationship(type = "FROM")
  private Dot fromDot;

  /**
   * The dot the edge ends at.
   */
  @Relationship(type = "TO")
  private Dot toDot;

  /**
   * Whether the edge is still undrawn (available) or already drawn by a player.
   */
  @JsonProperty private boolean isEdgeAvailable;

  /**
   * The id of the player who drew the edge, null while the edge is undrawn.
   */
  @JsonProperty private String userId;

  /**
   * The position of the edge on the board, in render order.
   */
  @JsonProperty private int orderEdge;
}
