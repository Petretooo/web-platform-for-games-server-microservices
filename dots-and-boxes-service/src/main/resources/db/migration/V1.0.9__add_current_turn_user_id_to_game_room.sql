-- P1 fix: server-enforced turn order for dots-and-boxes.
-- The game had no turn concept at all - either player could draw edges at
-- any time, and a malicious client could race moves. Rules implemented:
--   * the first player starts once the room is full (set on second join),
--   * completing a box earns an extra turn (classic rule),
--   * any other accepted move passes the turn to the opponent,
--   * NULL = unassigned (legacy rooms); the first accepted move assigns it.
ALTER TABLE game_room ADD COLUMN current_turn_user_id varchar(36) NULL;