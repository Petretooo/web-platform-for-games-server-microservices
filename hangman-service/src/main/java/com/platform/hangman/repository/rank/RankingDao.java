package com.platform.hangman.repository.rank;

import com.platform.hangman.model.Ranking;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

/**
 * The Spring Data repository over the hangman leaderboard, including specification-based queries
 * used by the rank filters.
 */
public interface RankingDao
    extends JpaRepository<Ranking, String>,
        CrudRepository<Ranking, String>,
        JpaSpecificationExecutor<Ranking> {

  /**
   * Lists the top ten leaderboard entries ordered by score, descending.
   *
   * @return the top ten ranking entries
   */
  List<Ranking> findTop10ByOrderByScoreDesc();
}
