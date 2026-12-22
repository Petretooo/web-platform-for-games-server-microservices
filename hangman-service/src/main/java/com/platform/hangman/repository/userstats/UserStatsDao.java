package com.platform.hangman.repository.userstats;

import com.platform.hangman.model.UserStats;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The Spring Data repository over the per-user hangman stats.
 */
public interface UserStatsDao extends JpaRepository<UserStats, String> {

  /**
   * Lists the stats rows of one user, matched on the read-only mapped id column.
   *
   * @param userId the id of the user
   * @return the stats rows of the user
   */
  List<UserStats> findByIdUserStats(String userId);
}
