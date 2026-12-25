-- GAME-13: authoritative room state machine. The room's lifecycle state and
-- per-player readiness are persisted server-side instead of being echoed
-- from client lobby payloads. Existing rows count as CREATED (no player
-- seated yet is the safe default; join/leave recompute the state).
ALTER TABLE tictactoe_game_room ADD COLUMN room_state varchar(16) NOT NULL DEFAULT 'CREATED';
ALTER TABLE tictactoe_game_room ADD COLUMN first_user_ready boolean NOT NULL DEFAULT false;
ALTER TABLE tictactoe_game_room ADD COLUMN second_user_ready boolean NOT NULL DEFAULT false;
