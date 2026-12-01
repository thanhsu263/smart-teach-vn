-- EXPLAIN ANALYZE of the question bank search, on the data of question-bank-seed.sql. Run with
-- psql (it uses \gset). The queries are the ones QuestionSearchRepository sends, with values
-- inlined. Each "without" variant drops an index inside a transaction that is rolled back.
SELECT id AS owner FROM users WHERE email = 'bank1@example.com' \gset

\echo '== 1. one teacher, text "phuong trinh": stored search_vector (V8)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
WITH search AS (
    SELECT to_tsquery('simple', string_agg(word || ':*', ' & ')) AS query
    FROM regexp_split_to_table(immutable_unaccent('phuong trinh'), '[^[:alnum:]]+') AS word
    WHERE word <> ''
)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner AND q.search_vector @@ (SELECT query FROM search)
ORDER BY ts_rank(q.search_vector, (SELECT query FROM search)) DESC, z.updated_at DESC, q.quiz_id DESC, q.position
LIMIT 10;

\echo '== 2. one teacher, same text: tsvector computed for every row (no stored column)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
WITH search AS (
    SELECT to_tsquery('simple', string_agg(word || ':*', ' & ')) AS query
    FROM regexp_split_to_table(immutable_unaccent('phuong trinh'), '[^[:alnum:]]+') AS word
    WHERE word <> ''
)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner
  AND to_tsvector('simple', immutable_unaccent(q.prompt)) @@ (SELECT query FROM search)
ORDER BY ts_rank(to_tsvector('simple', immutable_unaccent(q.prompt)), (SELECT query FROM search)) DESC,
         z.updated_at DESC, q.quiz_id DESC, q.position
LIMIT 10;

\echo '== 3. one teacher, tag "lớp 10"'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner AND q.tags @> ARRAY['lớp 10']::varchar[]
ORDER BY z.updated_at DESC, q.quiz_id DESC, q.position LIMIT 10;

\echo '== 4. all 202,500 questions, text "tich phan logarit": GIN on search_vector'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT count(*) FROM questions
WHERE search_vector @@ to_tsquery('simple', 'tich:* & phan:* & logarit:*');

\echo '== 5. all questions, tag "lớp 10": GIN on tags'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT count(*) FROM questions WHERE tags @> ARRAY['lớp 10']::varchar[];

\echo '== 6. one teacher, no filter, first version: ORDER BY q.id DESC'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner
ORDER BY q.id DESC LIMIT 10;

\echo '== 7. one teacher, no filter: ORDER BY the quiz order (QuestionSearchRepository)'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner
ORDER BY z.updated_at DESC, q.quiz_id DESC, q.position LIMIT 10;

BEGIN;
DROP INDEX ix_questions_search;
DROP INDEX ix_questions_tags;

\echo '== 1 without ix_questions_search'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
WITH search AS (
    SELECT to_tsquery('simple', string_agg(word || ':*', ' & ')) AS query
    FROM regexp_split_to_table(immutable_unaccent('phuong trinh'), '[^[:alnum:]]+') AS word
    WHERE word <> ''
)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner AND q.search_vector @@ (SELECT query FROM search)
ORDER BY ts_rank(q.search_vector, (SELECT query FROM search)) DESC, z.updated_at DESC, q.quiz_id DESC, q.position
LIMIT 10;

\echo '== 3 without ix_questions_tags'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT q.id FROM questions q JOIN quizzes z ON z.id = q.quiz_id
WHERE z.owner_id = :owner AND q.tags @> ARRAY['lớp 10']::varchar[]
ORDER BY z.updated_at DESC, q.quiz_id DESC, q.position LIMIT 10;

\echo '== 4 without ix_questions_search'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT count(*) FROM questions
WHERE search_vector @@ to_tsquery('simple', 'tich:* & phan:* & logarit:*');

\echo '== 5 without ix_questions_tags'
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT count(*) FROM questions WHERE tags @> ARRAY['lớp 10']::varchar[];
ROLLBACK;
