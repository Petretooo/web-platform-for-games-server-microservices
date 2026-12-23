-- SEC-11: uniqueness is enforced by the database, not only by the
-- application-level lookup in AuthServiceImpl.registerUser. Two
-- concurrent sign-ups for the same username/email both pass the lookup;
-- the unique index makes exactly one of them succeed and the other fail
-- with a constraint violation, which user-service maps to 409.
CREATE UNIQUE INDEX uk_user_username ON user (username);
CREATE UNIQUE INDEX uk_user_email ON user (email);
