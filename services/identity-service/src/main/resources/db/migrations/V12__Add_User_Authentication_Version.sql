ALTER TABLE users ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 1;
ALTER TABLE users ADD CONSTRAINT ck_users_auth_version CHECK (auth_version > 0);
