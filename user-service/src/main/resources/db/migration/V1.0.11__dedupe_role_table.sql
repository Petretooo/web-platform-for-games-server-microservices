-- CODE-04 data repair: the old User.roles CascadeType.ALL persisted a fresh Role row on
-- every signup, leaving many duplicate rows per role name. Keep the earliest row per role
-- name, repoint the join rows to it, then drop the duplicates. Idempotent: with no
-- duplicates every statement is a no-op.
UPDATE user_role ur
JOIN role r ON ur.role_id = r.role_id
JOIN role keep
  ON keep.role = r.role
 AND keep.role_id = (SELECT MIN(role_id) FROM role WHERE role = r.role)
SET ur.role_id = keep.role_id
WHERE ur.role_id <> keep.role_id;

UPDATE role_permission rp
JOIN role r ON rp.role_id = r.role_id
JOIN role keep
  ON keep.role = r.role
 AND keep.role_id = (SELECT MIN(role_id) FROM role WHERE role = r.role)
SET rp.role_id = keep.role_id
WHERE rp.role_id <> keep.role_id;

DELETE r FROM role r
JOIN role keep
  ON keep.role = r.role
 AND keep.role_id < r.role_id;
