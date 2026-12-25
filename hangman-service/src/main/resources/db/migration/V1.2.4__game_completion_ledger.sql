-- GAME-15: unified game completion and ranking transaction. One ledger row
-- per finished game, written in the same transaction as the game stats, user
-- stats and ranking update; the UNIQUE(game_id) constraint makes a replay a
-- no-op. The row doubles as the transactional outbox entry for the
-- completion event (event_payload + published flag).
CREATE TABLE IF NOT EXISTS game_completion(
    completion_id varchar(36) PRIMARY KEY not null,
    game_id varchar(36) not null,
    status varchar(20) not null,
    score int,
    completed_at datetime not null,
    event_payload text not null,
    published boolean not null default false,
    UNIQUE (game_id)
);
CREATE INDEX IF NOT EXISTS idx_game_completion_published ON game_completion (published, completed_at);
