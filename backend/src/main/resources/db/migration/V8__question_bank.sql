-- Question bank: tags and Vietnamese full-text search over a teacher's questions (Phase 17).

-- unaccent turns "phương trình" into "phuong trinh" (and đ into d), so a search typed without
-- diacritics still finds the question. It is a trusted extension, so the database owner can create
-- it on Neon without superuser rights.
CREATE EXTENSION IF NOT EXISTS unaccent;

-- unaccent() is only STABLE, because it looks its dictionary up through search_path; a generated
-- column needs an IMMUTABLE expression. Naming the dictionary explicitly fixes the result, which
-- is the usual way to wrap it.
CREATE FUNCTION immutable_unaccent(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    RETURN public.unaccent('public.unaccent'::regdictionary, $1);

-- tags: lowercase labels such as "hình học", at most 5 per question (lengths checked by the API).
-- search_vector: computed by PostgreSQL on every insert, never written by the application.
-- 'simple' keeps every word as it is (no stemming): PostgreSQL has no Vietnamese dictionary, and
-- Vietnamese words do not change form anyway.
ALTER TABLE questions
    ADD COLUMN tags VARCHAR(30)[] NOT NULL CONSTRAINT df_questions_tags DEFAULT '{}',
    ADD CONSTRAINT ck_questions_tags CHECK (cardinality(tags) <= 5),
    ADD COLUMN search_vector TSVECTOR NOT NULL
        GENERATED ALWAYS AS (to_tsvector('simple', immutable_unaccent(prompt))) STORED;

CREATE INDEX ix_questions_search ON questions USING GIN (search_vector);
CREATE INDEX ix_questions_tags ON questions USING GIN (tags);
