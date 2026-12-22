package com.platform.dotsandboxes.repository.dot;

import com.platform.dotsandboxes.model.Dot;
import java.util.Optional;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.data.repository.query.Param;

/**
 * The persistence access to the dots of the boards: the corner nodes of the board graph, seeded
 * once and shared by every game.
 */
public interface DotRepository extends Neo4jRepository<Dot, String> {

  /**
   * Finds the board dot addressed by the given axis coordinates. The lookup is an explicit Cypher
   * query rather than a derived method: the {@code xAxis}/{@code yAxis} property names break the
   * method-name parsing of the derived-query machinery (the getter {@code getXAxis()} makes the
   * bean property {@code XAxis}, which never matches the field-based persistent property).
   *
   * @param xAxis the column coordinate (letter) of the dot
   * @param yAxis the row coordinate (number) of the dot
   * @return the dot with the given coordinates, empty when no such dot exists
   */
  @Query("MATCH (dot:Dot {xAxis: $xAxis, yAxis: $yAxis}) RETURN dot")
  Optional<Dot> findByXAxisAndYAxis(@Param("xAxis") String xAxis, @Param("yAxis") String yAxis);
}
