-- Essay questions graded by the teacher, and files attached to an answer (Phase 18).

ALTER TABLE questions DROP CONSTRAINT ck_questions_kind;
ALTER TABLE questions ADD CONSTRAINT ck_questions_kind
    CHECK (kind IN ('single', 'true_false', 'multi', 'short_text', 'essay'));

-- pending_review: submitted, but an essay still waits for the teacher, so there is no score yet.
ALTER TABLE attempts DROP CONSTRAINT ck_attempts_status;
ALTER TABLE attempts ADD CONSTRAINT ck_attempts_status
    CHECK (status IN ('in_progress', 'pending_review', 'submitted', 'invalidated'));
ALTER TABLE attempts DROP CONSTRAINT ck_attempts_submitted;
ALTER TABLE attempts ADD CONSTRAINT ck_attempts_submitted
    CHECK ((status IN ('pending_review', 'submitted')) = (submitted_at IS NOT NULL));

-- An essay of 5000 characters is longer than 1000 once written as JSON (quotes, \n escapes).
ALTER TABLE attempt_answers ALTER COLUMN answer TYPE VARCHAR(12000);
ALTER TABLE attempt_answers ADD COLUMN feedback VARCHAR(1000) NULL;

-- The bytes live in object storage (Cloudflare R2); this row says where. attempt_id becomes NULL
-- when the attempt is deleted (retention job, deleted class or assignment): the row then marks an
-- object that the nightly cleanup still has to delete from the bucket before deleting the row.
CREATE TABLE attempt_files (
    id           BIGINT GENERATED ALWAYS AS IDENTITY CONSTRAINT pk_attempt_files PRIMARY KEY,
    attempt_id   BIGINT        NULL,
    position     INT           NOT NULL,
    object_key   VARCHAR(200)  NOT NULL,
    file_name    VARCHAR(200)  NOT NULL,
    content_type VARCHAR(100)  NOT NULL,
    size_bytes   BIGINT        NOT NULL,
    -- false between the presigned upload URL and the check of the uploaded bytes.
    uploaded     BOOLEAN       NOT NULL CONSTRAINT df_attempt_files_uploaded DEFAULT false,
    created_at   TIMESTAMPTZ   NOT NULL CONSTRAINT df_attempt_files_created_at DEFAULT now(),
    CONSTRAINT fk_attempt_files_attempt FOREIGN KEY (attempt_id) REFERENCES attempts (id) ON DELETE SET NULL,
    CONSTRAINT uq_attempt_files_object_key UNIQUE (object_key),
    CONSTRAINT ck_attempt_files_size CHECK (size_bytes BETWEEN 1 AND 10485760)
);
CREATE INDEX ix_attempt_files_attempt ON attempt_files (attempt_id, position);
-- The cleanup only looks at orphans and unfinished uploads, a few rows out of many.
CREATE INDEX ix_attempt_files_cleanup ON attempt_files (created_at)
    WHERE attempt_id IS NULL OR NOT uploaded;
