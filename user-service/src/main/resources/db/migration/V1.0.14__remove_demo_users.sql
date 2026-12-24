-- DB-02: separate demo fixtures from production data.
--
-- V1.0.5 seeded five demo accounts (Petretooo, Krasimi551, ColdBlood,
-- Yoda, Simonka) with plaintext passwords, later hashed by V1.0.10.
-- Applied migrations must not be rewritten, so this migration removes
-- the fixtures instead: every fresh install and every upgrade from a
-- baseline that included V1.0.5 ends with no demo credentials in the
-- user table. Reference data (roles, permissions, role_permission) is
-- production data and is kept. Idempotent: the DELETEs are no-ops when
-- the fixtures are already gone.
DELETE FROM user_role
 WHERE user_id IN (
   'user6de7-fd18-3v73-8bca-b6daecd57317',
   'user6ffa-fd18-3v73-8bca-b6daecd57317',
   'user23e7-fd18-3243-8bca-b6daecd57317',
   'user1117-fd18-3v73-8bca-b6daecd57317',
   'user6666-fd18-3v73-8bca-b6daecd57317'
 );

DELETE FROM user
 WHERE username IN ('Petretooo', 'Krasimi551', 'ColdBlood', 'Yoda', 'Simonka');
