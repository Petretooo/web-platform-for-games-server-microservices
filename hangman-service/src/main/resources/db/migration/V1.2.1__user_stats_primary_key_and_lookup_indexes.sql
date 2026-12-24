-- DB-03: relational invariants and lookup indexes for hangman.
--
-- user_stats declared user_stats_id NOT NULL but no primary key, so
-- duplicate stats rows for the same id were possible at the database
-- level. Dedupe defensively (keep the first row per id; no-op when
-- already clean), then add the primary key. The remaining indexes
-- serve the actual query patterns: UserStatsDao.findByIdUserStats
-- (user_id), leaderboard filters on id_user_rank, and reverse
-- membership lookups on hangman_game_user.user_id. The
-- hangman_game_user primary key (game_id, user_id) already enforces
-- game-membership uniqueness; the index only speeds the reverse
-- lookup. user_id columns have no foreign key because users live in
-- user-service's separate database.
DELETE FROM user_stats
 WHERE user_stats_id IN (
   SELECT user_stats_id FROM (
     SELECT user_stats_id,
            ROW_NUMBER() OVER (PARTITION BY user_stats_id ORDER BY user_stats_id) AS rn
       FROM user_stats
   ) ranked
   WHERE rn > 1
 );

ALTER TABLE user_stats ADD PRIMARY KEY (user_stats_id);

CREATE INDEX idx_user_stats_user_id ON user_stats (user_id);
CREATE INDEX idx_ranking_user ON ranking (id_user_rank);
CREATE INDEX idx_hangman_game_user_user ON hangman_game_user (user_id);
