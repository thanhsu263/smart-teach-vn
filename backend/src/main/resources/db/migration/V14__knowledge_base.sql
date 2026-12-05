-- Knowledge base for the chatbots (Phase 24): the app's own guide (owner_id NULL) and documents a
-- Pro teacher uploads. A document is split into chunks; each chunk has an embedding from Voyage.
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE kb_documents (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- NULL: a page of the help guide, loaded from the backend's resources on startup.
    owner_id        BIGINT       REFERENCES users (id) ON DELETE CASCADE,
    title           VARCHAR(200) NOT NULL CONSTRAINT ck_kb_documents_title CHECK (char_length(btrim(title)) >= 1),
    -- SHA-256 of the text: the help guide is embedded again only when a page changed.
    content_hash    VARCHAR(64)  NOT NULL,
    char_count      INTEGER      NOT NULL,
    chunk_count     INTEGER      NOT NULL,
    -- Vectors from different models cannot be compared, so search only uses the current model's.
    embedding_model VARCHAR(50)  NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_kb_documents_owner ON kb_documents (owner_id);
CREATE UNIQUE INDEX uq_kb_documents_help_title ON kb_documents (title) WHERE owner_id IS NULL;

CREATE TABLE kb_chunks (
    id          BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id BIGINT        NOT NULL REFERENCES kb_documents (id) ON DELETE CASCADE,
    position    INTEGER       NOT NULL,
    content     VARCHAR(2000) NOT NULL,
    embedding   vector(1024)  NOT NULL,
    CONSTRAINT uq_kb_chunks_position UNIQUE (document_id, position)
);

-- No HNSW index on purpose: every search is limited to one teacher's documents (at most 20) or to
-- the guide, a few thousand rows at most, where an exact scan takes milliseconds. An approximate
-- index would first take the nearest rows of the whole table and filter by owner afterwards, so a
-- teacher with few documents could get fewer results than asked for.
