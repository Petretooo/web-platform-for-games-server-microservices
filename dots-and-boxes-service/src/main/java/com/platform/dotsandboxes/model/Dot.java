package com.platform.dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/**
 * One dot of the dots-and-boxes board: the grid corner every edge connects, addressed by its
 * axis coordinates. Stored as a Neo4j node — the board is a graph whose corners are dots and
 * whose lines are {@link Edge} nodes between them.
 */
@Node("Dot")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Dot {

  /**
   * The unique id of the dot.
   */
  @Id @JsonProperty private String dotId;

  /**
   * The column coordinate of the dot, the letter of its name.
   */
  @JsonProperty private String xAxis;

  /**
   * The row coordinate of the dot, the number of its name.
   */
  @JsonProperty private String yAxis;
}
