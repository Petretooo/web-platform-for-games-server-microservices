-- SEC-12: seed the moderator role (ROLE_PM) with read + edit
-- permissions. Permission matrix: ROLE_USER = read; ROLE_PM = read,
-- edit; ROLE_ADMIN = read, create, edit, delete (see RoleEnum).
INSERT INTO role(role_id, role)
VALUES('role6de9-fd18-3v73-8bca-game1cd57318', 'ROLE_PM');
INSERT INTO role_permission(role_id, permission_id)
VALUES('role6de9-fd18-3v73-8bca-game1cd57318', 'perm6de9-fd18-3v73-8bca-game1cd57317');
INSERT INTO role_permission(role_id, permission_id)
VALUES('role6de9-fd18-3v73-8bca-game1cd57318', 'perm6de8-fd18-3v73-8bca-game1cd57317');
