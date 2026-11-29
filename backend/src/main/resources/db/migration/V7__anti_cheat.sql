-- Basic anti-cheating (Phase 16).

-- Optional time limit per attempt, counted by the server from the moment the student starts.
ALTER TABLE assignments
    ADD COLUMN time_limit_minutes INT NULL
        CONSTRAINT ck_assignments_time_limit CHECK (time_limit_minutes BETWEEN 1 AND 300);

-- shuffle_seed: question and option order of this attempt; NULL (attempts started before this
-- migration) keeps the quiz order. tab_leaves: how often the student left the tab, capped so a
-- script cannot grow it without end; shown to the teacher, never subtracted from the score.
ALTER TABLE attempts
    ADD COLUMN shuffle_seed BIGINT NULL,
    ADD COLUMN tab_leaves INT NOT NULL CONSTRAINT df_attempts_tab_leaves DEFAULT 0
        CONSTRAINT ck_attempts_tab_leaves CHECK (tab_leaves BETWEEN 0 AND 100);
