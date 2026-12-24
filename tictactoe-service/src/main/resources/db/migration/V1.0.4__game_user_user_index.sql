-- DB-03: lookup index for tictactoe membership.
--
-- The tictactoe_game_user primary key (game_id, user_id) already
-- enforces game-membership uniqueness; this index serves reverse
-- membership lookups by user_id. user_id has no foreign key because
-- users live in user-service's separate database.
CREATE INDEX idx_tictactoe_game_user_user ON tictactoe_game_user (user_id);
