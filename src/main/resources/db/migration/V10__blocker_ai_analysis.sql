CREATE TABLE IF NOT EXISTS blocker_ai_analysis (
 id BIGSERIAL PRIMARY KEY,
 blocker_id BIGINT NOT NULL REFERENCES blocker(id) ON DELETE CASCADE,
 category VARCHAR(30) NOT NULL,
 severity VARCHAR(20) NOT NULL,
 required_skills TEXT,
 explanation TEXT,
 possible_causes TEXT,
 debugging_steps TEXT,
 possible_solutions TEXT,
 analyzed_at TIMESTAMP WITH TIME ZONE NOT NULL,
 provider_name VARCHAR(100) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_blocker_ai_analysis_blocker ON blocker_ai_analysis(blocker_id, analyzed_at);
