ALTER TABLE users ADD COLUMN lock_source VARCHAR(16);
UPDATE users SET lock_source = 'ADMIN' WHERE is_locked = true;
ALTER TABLE users ADD CONSTRAINT users_lock_source_check
    CHECK (lock_source IN ('ADMIN', 'TEACHER'));
CREATE INDEX idx_student_invitation_mail_recipient_generation ON background_jobs
    ((payload->>'recipientUserId'), (payload->>'generation'), created_at DESC, id DESC)
    WHERE type = 'STUDENT_INVITATION_MAIL';
