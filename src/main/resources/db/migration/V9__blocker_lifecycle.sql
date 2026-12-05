ALTER TABLE blocker ADD COLUMN IF NOT EXISTS assigned_member_id BIGINT REFERENCES member(id);
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS assigned_by_member_id BIGINT REFERENCES member(id);
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS resolution_deadline TIMESTAMP WITH TIME ZONE;
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS lifecycle_status VARCHAR(20) NOT NULL DEFAULT 'OPEN';
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS resolution_description TEXT;
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS resolution_notes TEXT;
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS resolved_by_member_id BIGINT REFERENCES member(id);
ALTER TABLE blocker ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX IF NOT EXISTS idx_blocker_assigned_member ON blocker(assigned_member_id);
CREATE INDEX IF NOT EXISTS idx_blocker_deadline_status ON blocker(resolution_deadline, lifecycle_status);
CREATE TABLE IF NOT EXISTS blocker_history (id BIGSERIAL PRIMARY KEY, blocker_id BIGINT NOT NULL REFERENCES blocker(id) ON DELETE CASCADE, event_type VARCHAR(40) NOT NULL, actor_member_id BIGINT REFERENCES member(id), previous_value TEXT, new_value TEXT, occurred_at TIMESTAMP WITH TIME ZONE NOT NULL);
CREATE INDEX IF NOT EXISTS idx_blocker_history_blocker ON blocker_history(blocker_id, occurred_at);
CREATE TABLE IF NOT EXISTS blocker_comment (id BIGSERIAL PRIMARY KEY, blocker_id BIGINT NOT NULL REFERENCES blocker(id) ON DELETE CASCADE, author_member_id BIGINT NOT NULL REFERENCES member(id), text TEXT NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL);
CREATE INDEX IF NOT EXISTS idx_blocker_comment_blocker ON blocker_comment(blocker_id, created_at);


UPDATE blocker SET lifecycle_status = 'RESOLVED' WHERE status = 'RESOLVED';
UPDATE blocker SET lifecycle_status = 'BLOCKED' WHERE status = 'UNRESOLVED';
