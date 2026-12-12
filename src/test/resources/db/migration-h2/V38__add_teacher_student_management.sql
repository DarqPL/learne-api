ALTER TABLE users ADD COLUMN lock_source VARCHAR(16);
UPDATE users SET lock_source = 'ADMIN' WHERE is_locked = true;
ALTER TABLE users ADD CONSTRAINT users_lock_source_check
    CHECK (lock_source IN ('ADMIN', 'TEACHER'));
