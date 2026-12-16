-- P1 fix: edge.game_id had NO foreign key to game. Deleting a game cascaded
-- to game_room/game_box/game_user but orphaned all 144 edge rows of that
-- game forever (they only reference box/dot templates, which outlive games).
-- Step 1: purge legacy orphans (edges whose game no longer exists).
DELETE e FROM edge e
    LEFT JOIN game g ON e.game_id = g.game_id
WHERE g.game_id IS NULL;

-- Step 2: add the FK with cascade delete so future game deletions clean up
-- their edges automatically.
ALTER TABLE edge
    ADD CONSTRAINT fk_edge_game FOREIGN KEY (game_id) REFERENCES game(game_id)
    ON DELETE CASCADE ON UPDATE CASCADE;