-- AI question drafts (Phase 19). One row per request; the drafts wait here until the teacher has
-- reviewed them and saved a quiz through the normal quiz API. The source text or PDF is not kept.

CREATE TABLE generation_jobs (
    id             BIGINT GENERATED ALWAYS AS IDENTITY CONSTRAINT pk_generation_jobs PRIMARY KEY,
    owner_id       BIGINT        NOT NULL,
    status         VARCHAR(10)   NOT NULL,
    source_kind    VARCHAR(4)    NOT NULL,
    question_count INT           NOT NULL,
    -- Drafts that passed the quiz rules, as a JSON array of questions.
    questions      JSONB         NULL,
    -- Drafts that were dropped, with the reasons shown to the teacher.
    rejected       JSONB         NULL,
    error          VARCHAR(300)  NULL,
    created_at     TIMESTAMPTZ   NOT NULL,
    finished_at    TIMESTAMPTZ   NULL,
    CONSTRAINT fk_generation_jobs_owner FOREIGN KEY (owner_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_generation_jobs_status CHECK (status IN ('queued', 'running', 'done', 'failed')),
    CONSTRAINT ck_generation_jobs_source CHECK (source_kind IN ('text', 'pdf')),
    CONSTRAINT ck_generation_jobs_count CHECK (question_count BETWEEN 1 AND 20),
    CONSTRAINT ck_generation_jobs_finished CHECK ((status IN ('done', 'failed')) = (finished_at IS NOT NULL))
);
-- The daily quota counts a teacher's jobs since midnight; the cleanup deletes old ones.
CREATE INDEX ix_generation_jobs_owner_created ON generation_jobs (owner_id, created_at);
CREATE INDEX ix_generation_jobs_created ON generation_jobs (created_at);
