-- DB-04: popularity sums are computed by SQL GROUP BY over the whole table, so the
-- counter must not overflow an int at large volumes. Widen it to BIGINT and index
-- the (game_title, game_mode) composite key the aggregation groups by.
UPDATE stats SET popularity_counter = 1 WHERE popularity_counter IS NULL;
ALTER TABLE stats MODIFY COLUMN popularity_counter BIGINT NOT NULL DEFAULT 1;
CREATE INDEX idx_stats_title_mode ON stats (game_title, game_mode);
