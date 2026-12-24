-- DB-02: separate demo fixtures from production data.
--
-- V1.0.5-V1.0.8 and V1.1.2 seeded demo games, game stats, user stats,
-- rankings and game-user links referencing the demo accounts removed
-- by user-service V1.0.14. Applied migrations must not be rewritten,
-- so this migration removes the fixtures instead: every fresh install
-- and every upgrade from a baseline that included them ends with no
-- demo rows. The word dictionary (V1.1.0) is production reference data
-- and is kept. Idempotent: the DELETEs are no-ops when the fixtures
-- are already gone. Order respects the hangman_game foreign keys.
DELETE FROM hangman_game_user
 WHERE game_id IN (
   'game1117-fd18-3v73-8bca-b6daecd57317',
   'game1234-fd18-3v73-8bca-b6daecd57317',
   'game12f3-fd18-3v73-8bca-b6daecd57317',
   'game5632-fd18-3v73-8bca-b6daecd57317',
   'game9932-fd18-3v73-8bca-b6daecd57317',
   'game2w32-fd18-3v73-8bca-b6daecd57317'
 );

DELETE FROM hangman_game_stats
 WHERE game_id IN (
   'game1117-fd18-3v73-8bca-b6daecd57317',
   'game1234-fd18-3v73-8bca-b6daecd57317',
   'game12f3-fd18-3v73-8bca-b6daecd57317',
   'game5632-fd18-3v73-8bca-b6daecd57317',
   'game9932-fd18-3v73-8bca-b6daecd57317',
   'game2w32-fd18-3v73-8bca-b6daecd57317'
 );

DELETE FROM user_stats
 WHERE user_stats_id IN (
   'user6de7-fd18-3v73-8bca-stat1cd57317',
   'user6de7-fd18-3v73-8bca-stat2cd57317',
   'user6de7-fd18-3v73-8bca-stat3cd57317',
   'user6de7-fd18-3v73-8bca-stat4cd57317',
   'user6de7-fd18-3v73-8bca-stat5cd57317',
   'user6de7-fd18-3v73-8bca-stat6cd57317'
 );

DELETE FROM ranking
 WHERE rank_id IN (
   'rank6de7-fd18-3v73-8bca-b6daecd57317',
   'rank1de7-fd18-3v73-8bca-b6daecd57317',
   'rank2de7-fd18-3v73-8bca-b6daecd57317',
   'rank3de7-fd18-3v73-8bca-b6daecd57317',
   'rank4de7-fd18-3v73-8bca-b6daecd57317',
   'rank5de7-fd18-3v73-8bca-b6daecd57317'
 );

DELETE FROM hangman_game
 WHERE game_id IN (
   'game1117-fd18-3v73-8bca-b6daecd57317',
   'game1234-fd18-3v73-8bca-b6daecd57317',
   'game12f3-fd18-3v73-8bca-b6daecd57317',
   'game5632-fd18-3v73-8bca-b6daecd57317',
   'game9932-fd18-3v73-8bca-b6daecd57317',
   'game2w32-fd18-3v73-8bca-b6daecd57317'
 );
