-- DB-03: relational invariants for the reference tables.
--
-- V1.0.11 deduped role rows but left no constraint preventing the
-- next duplicate, and permission rows were never deduped or
-- constrained at all. Dedupe defensively (idempotent: no-ops when
-- already clean, as after V1.0.11) and then enforce uniqueness at
-- the database, so a duplicate role/permission name is rejected by
-- the actual database instead of by application convention.
UPDATE role_permission rp
JOIN permission p ON rp.permission_id = p.permission_id
JOIN permission keep
  ON keep.permission = p.permission
 AND keep.permission_id = (SELECT MIN(permission_id) FROM permission WHERE permission = p.permission)
SET rp.permission_id = keep.permission_id
WHERE rp.permission_id <> keep.permission_id;

DELETE p FROM permission p
JOIN permission keep
  ON keep.permission = p.permission
 AND keep.permission_id < p.permission_id;

CREATE UNIQUE INDEX uk_role_name ON role (role);
CREATE UNIQUE INDEX uk_permission_name ON permission (permission);
