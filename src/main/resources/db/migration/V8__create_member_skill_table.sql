CREATE TABLE member_skill (
    member_id BIGINT NOT NULL,
    skill VARCHAR(100) NOT NULL,

    CONSTRAINT fk_member_skill_member
        FOREIGN KEY (member_id)
        REFERENCES member(id)
        ON DELETE CASCADE,

    CONSTRAINT uk_member_skill
        UNIQUE (member_id, skill)
);

CREATE INDEX idx_member_skill_member_id
    ON member_skill(member_id);