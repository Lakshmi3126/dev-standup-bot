CREATE TABLE task (
    id BIGSERIAL PRIMARY KEY,

    team_id BIGINT NOT NULL,
    assigned_member_id BIGINT NOT NULL,

    title VARCHAR(150) NOT NULL,
    description TEXT,

    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(20) NOT NULL DEFAULT 'TODO',

    due_date DATE,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_task_team
        FOREIGN KEY (team_id) REFERENCES team(id),

    CONSTRAINT fk_task_member
        FOREIGN KEY (assigned_member_id) REFERENCES member(id),

    CONSTRAINT chk_task_priority
        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),

    CONSTRAINT chk_task_status
        CHECK (status IN ('TODO', 'IN_PROGRESS', 'BLOCKED', 'COMPLETED'))
);

CREATE INDEX idx_task_team_id ON task(team_id);
CREATE INDEX idx_task_assigned_member_id ON task(assigned_member_id);