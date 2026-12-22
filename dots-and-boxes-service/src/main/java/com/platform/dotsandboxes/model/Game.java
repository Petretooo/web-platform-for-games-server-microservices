package com.platform.dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;
import org.springframework.hateoas.Links;

/**
 * One played dots-and-boxes game: the board the room renders and the two players who took part.
 * Stored as a Neo4j node: the board boxes hang off it via the {@code HAS_BOX} relationship and
 * the players via the {@code HAS_MEMBER} relationship — both hidden from the wire to keep the
 * room payload small.
 *
 * <p>The game is deliberately not a hateoas {@code RepresentationModel}: Spring Data Neo4j maps
 * every inherited field of the model into the graph, dragging the hateoas link internals
 * (Link → Affordance → MediaType → Charset) into the mapping. The wire contract of the clients is
 * kept instead by the explicit {@link #getLinks()} surface below, which serializes the same empty
 * {@code "links"} array the representation model produced.
 */
@Node("Game")
@Setter
@Getter
@NoArgsConstructor
public class Game {

  /**
   * The unique id of the game.
   */
  @Id @JsonProperty private String id;

  /**
   * The username of the winner, null while the game runs.
   */
  @JsonProperty private String winnerUsername;

  /**
   * The boxes of the board, each carrying its ownership state; hidden from the wire to keep the
   * room payload small.
   */
  @Relationship(type = "HAS_BOX")
  @JsonIgnore
  private Set<Box> boxes;

  /**
   * The two players of the game; hidden from the wire to keep the room payload small. Replaces
   * the old MySQL join row — a player is a {@link Player} node linked by {@code HAS_MEMBER}.
   */
  @Relationship(type = "HAS_MEMBER")
  @JsonIgnore
  private Set<Player> players;

  /**
   * The hateoas links of the game: always empty, the wire shape the clients expect from the
   * representation-model base class the entity dropped for the Neo4j mapping.
   *
   * @return the empty link collection
   */
  @JsonProperty
  public Links getLinks() {

    return Links.NONE;
  }
}
