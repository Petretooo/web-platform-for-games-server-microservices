-- P0 fix: V1.0.5 seeded the demo accounts with PLAINTEXT passwords, which can never
-- pass BCrypt verification at login (security-service authenticates via
-- BCryptPasswordEncoder.matches). Replace them with BCrypt hashes ($2y$10$) of the
-- original plaintext passwords so the seeded accounts can actually sign in.
-- The "AND password = '<plaintext>'" guard keeps this migration idempotent:
-- if a row was already changed (e.g. via /signup flow), it is not re-hashed.
UPDATE user SET password = '$2y$10$9MhYsaxch7A/sFqAsOjWu.KeTDkeZ/hEX0CrsmdHj9Ju/VY5MJWdi'
 WHERE username = 'Petretooo' AND password = 'petretooo';

UPDATE user SET password = '$2y$10$/29ZxukgK5EXHp7.tAbIqOoPNXfvZ1nObsmaqu3FCW8ummsbHNnzm'
 WHERE username = 'Krasimi551' AND password = 'krasimi551';

UPDATE user SET password = '$2y$10$/rTxWiqSfJb3fl9Cs7k9k.nG/mnpzBs0u3hihrUO1mt49Fg1DQt9q'
 WHERE username = 'ColdBlood' AND password = 'coldblood';

UPDATE user SET password = '$2y$10$zRt16xNr9ittNtJ2aBExiO0a/LLJwP2JSC2WB6r/AcO/YUY5yrRL2'
 WHERE username = 'Yoda' AND password = 'yoda';

UPDATE user SET password = '$2y$10$GsaLK5yBXA.Hjj3I6W2iderUNEXOULe46vVeLrEgu4uzRDNRZPbSS'
 WHERE username = 'Simonka' AND password = 'simonka';