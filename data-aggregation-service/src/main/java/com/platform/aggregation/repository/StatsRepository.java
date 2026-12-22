package com.platform.aggregation.repository;

import com.platform.aggregation.model.Stats;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * JPA repository of the counted stats rows.
 */
@Repository
public interface StatsRepository extends JpaRepository<Stats, String> {

  /**
   * Returns every persisted row of the game with the given title.
   *
   * @param gameTitle the title of the game to look up
   * @return the rows of the title
   */
  List<Stats> findAllByGameTitle(String gameTitle);
}
