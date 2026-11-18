-- Flyway Migration: V2__add_token_version_to_users.sql
-- Adds token_version to users table to support server-side token invalidation upon logout (RF-058, AS-31)

ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 1;
