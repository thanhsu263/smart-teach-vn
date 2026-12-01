-- Fake data for EXPLAIN ANALYZE of the question bank search (see question-bank-explain.sql).
-- Run on an empty database that has the Flyway schema, never on a real one:
--   bank1@example.com, a teacher at the limit: 50 quizzes x 50 questions = 2,500 questions
--   2,000 other teachers x 4 quizzes x 25 questions                     = 200,000 questions
-- Prompts combine 30 Vietnamese school terms, so a term is in about 1 question in 10.
INSERT INTO users (email, password_hash, full_name)
SELECT 'bank' || g || '@example.com', 'not-a-hash', 'Teacher ' || g
FROM generate_series(1, 2001) g;

INSERT INTO quizzes (owner_id, title)
SELECT u.id, 'Quiz ' || q
FROM users u, generate_series(1, CASE WHEN u.email = 'bank1@example.com' THEN 50 ELSE 4 END) q;

CREATE TEMP TABLE terms (i, term) AS
SELECT row_number() OVER (), term FROM (VALUES
    ('phương trình'), ('đạo hàm'), ('tích phân'), ('hình học'), ('lịch sử'), ('địa lý'),
    ('Việt Nam'), ('thủ đô'), ('sông'), ('núi'), ('hàm số'), ('bất đẳng thức'), ('xác suất'),
    ('vectơ'), ('logarit'), ('chiến dịch'), ('triều đại'), ('khí hậu'), ('dân số'), ('kinh tế'),
    ('nghiệm'), ('giới hạn'), ('đồ thị'), ('tam giác'), ('đường tròn'), ('mặt phẳng'),
    ('cách mạng'), ('văn học'), ('ngữ pháp'), ('hóa học')) AS t(term);

INSERT INTO questions (quiz_id, position, kind, prompt, tags)
SELECT z.id, p,
       (ARRAY['single', 'true_false', 'multi', 'short_text'])[1 + (z.id + p) % 4],
       'Câu ' || p || ': ' || t1.term || ' và ' || t2.term || ' liên quan thế nào đến ' || t3.term || '?',
       CASE WHEN (z.id + p) % 3 = 0 THEN ARRAY['lớp 10'] ELSE ARRAY['lớp 11', 'ôn tập'] END::varchar[]
FROM quizzes z
JOIN users u ON u.id = z.owner_id
CROSS JOIN LATERAL generate_series(0, CASE WHEN u.email = 'bank1@example.com' THEN 49 ELSE 24 END) p
JOIN terms t1 ON t1.i = 1 + (z.id * 7 + p * 3) % 30
JOIN terms t2 ON t2.i = 1 + (z.id * 11 + p * 5) % 30
JOIN terms t3 ON t3.i = 1 + (z.id * 13 + p * 17) % 30;

ANALYZE;
