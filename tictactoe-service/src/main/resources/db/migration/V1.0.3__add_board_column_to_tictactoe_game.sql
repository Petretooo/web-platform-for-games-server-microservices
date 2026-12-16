-- P1 fix: server-authoritative tic-tac-toe board.
-- The board used to live only on the client and was shipped with every move,
-- so any client could fabricate a winning position. It is now persisted
-- server-side; '.' = empty cell, 'X'/'O' = player marks.
-- Existing rows get the empty-board default; in-flight client-owned games
-- cannot be migrated (their state was never persisted anywhere).
ALTER TABLE tictactoe_game ADD COLUMN board varchar(9) NOT NULL DEFAULT '.........';