-- GAME-14: command IDs and game versions. The game version is bumped by every
-- accepted move; clients send the version they played against as
-- expectedVersion and a stale value is rejected with the current version.
-- Accepted moves are persisted verbatim so a retry with the same moveId
-- returns the stored result instead of applying the move twice.
ALTER TABLE tictactoe_game ADD COLUMN version bigint NOT NULL DEFAULT 0;
CREATE TABLE IF NOT EXISTS accepted_move(
    accepted_move_id varchar(36) PRIMARY KEY not null,
    game_room_id varchar(36) not null,
    move_id varchar(100) not null,
    sender_id varchar(36),
    result_json text not null,
    resulting_version bigint not null,
    UNIQUE (game_room_id, move_id)
);
