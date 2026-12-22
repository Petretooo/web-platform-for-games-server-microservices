package com.platform.dotsandboxes.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * One player taking part in a dots-and-boxes game: a Neo4j node linked to the {@link Game} by
 * the {@code HAS_MEMBER} relationship. Replaces the old MySQL join row — a player node is shared
 * by every game the player takes part in, and leaving a game removes the relationship, not the
 * player.
 */
@Node("Player")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Player {

  /**
   * The id of the user, as assigned by the user service.
   */
  @Id private String userId;
}
