# Tests and performance

What the tests cover and what was measured. Back to the [README](../README.md).

## Tests

```bash
cd backend && ./mvnw verify       # needs Docker running (Testcontainers)
cd frontend && npm run lint && npm run build
```

Integration tests start one PostgreSQL container and one RustFS container (S3 API) and share
a single Spring context. Auth tests
cover wrong password, expired and tampered tokens, refresh-token rotation and reuse, logout,
validation errors and role-protected endpoints (401 / 403 / 200). Class tests cover the full
CRUD flow, "another teacher gets 404" on every endpoint, one-time codes and stored hashes,
validation, the 20-class / 100-student limits and cascading deletes with existing attempts.
Quiz tests cover the rules of each question kind (unit tests), the save-replace order and limits
(Mockito), and over HTTP: CRUD with all four kinds, duplicate, 404 for another teacher, error
paths, the 3-query read and deleting a quiz that an assignment still points to.
Assignment tests cover grading for every kind (unit tests), the publish and schedule rules
(Mockito), and over HTTP the full flow publish → start → autosave → submit → analytics, hidden
answers before submitting, both reveal policies, 404 for wrong codes and tokens, invalidation
after a new access code, and the 90-day retention job. The item analysis is checked on a
dataset of 11 attempts computed by hand (difficulty, discrimination with ties at the group
boundary, grouping of `[2,1]`/`[1,2]` and of differently typed texts, attempts in progress left
out), plus the under-10 case, a draft and another teacher (404). A demo-data test checks that the seed
builds the expected classes, quizzes and results and can run twice.
Live quiz tests cover the room rules as unit tests (scoring, nickname rules, limits, auto-reveal,
stale timers, late and duplicate answers, ties, expiry) and, with the server on a random port,
a full game over HTTP, "another teacher gets 404", a real STOMP client that receives the
pushed states and is refused when it tries to send or subscribe to another topic, and a room
that survives a JSON round trip in the middle of a game. `LiveMultiInstanceIntegrationTest`
starts a second Spring context on the same PostgreSQL and Redis: 30 players join and answer at
the same moment through both instances and none is lost, both instances push the same state,
and when a question's time is up the two timers close it exactly once (one new version, one
push each). The rate limiter runs against a real Redis too: shared buckets, refill, expiring
keys, and requests let through when Redis is down.
Security & operations tests cover 429 with `Retry-After` per IP and per email, the full
password reset (old password and old sessions stop working, single use, expiry, hash-only
storage, unknown emails send nothing), `409` on a stale quiz or assignment save, the
`X-Request-Id` header and `requestId` in errors, and `/actuator/prometheus` (401 without the
password or with a teacher token, custom metrics with it).
Background job tests move time by editing rows: after the deadline, attempts in progress are
graded at the deadline and exactly one summary goes out however often the job runs; a close
does it in the same request; the reminder comes once, not for short assignments or when
everyone submitted, again after the deadline moves, and never when the teacher turned mails
off. Outbox tests check one send per mail, a failed send retried after its backoff, giving up
after 5 tries, no mail after a rollback, and that the jobs ran under a ShedLock lock.
Essay tests go through RustFS for real: a PNG uploaded with the presigned URL, a program
renamed to `.png` refused and deleted, wrong type / size / question, uploads after submitting
(409), the download link returning the bytes as an attachment, `pending_review` until the last
essay is marked, regrading, 404 for another teacher, and the retention job removing both the
row and the object.
AI tests run with the fake provider: drafts checked by the quiz rules with the broken one
reported, drafts saved as a quiz unchanged, provider failures, PDF magic bytes, input
validation, the daily quota (429) counted from Vietnam midnight with the smaller demo quota,
404 for another teacher, the SSE stream, and interrupted jobs failed on startup.
Excel tests read the real templates from `docs/templates`, wrong files (bad rows, a PNG renamed
to `.xlsx`, `.xls`, `.docx`, windows-1258 CSV, too many rows or columns), files over 2 MB, a
zip bomb (20 MB of zeros in under 100 KB) and a file with too many ZIP entries; over HTTP they
check preview vs. save, all-or-nothing, 404 for another teacher, and the exported workbook of
the assignment flow cell by cell.

The JaCoCo report is written to `backend/target/site/jacoco/index.html`. `mvn verify` fails if
line coverage of any `service` package drops below 70%.

Architecture rules are checked by ArchUnit (`ArchitectureTest`): controllers do not use
repositories, a feature module never touches another module's repositories or controllers (it
calls that module's service), `common` depends on no feature module, and modules have no
dependency cycles. Checkstyle (a short
rule set in `backend/config/checkstyle.xml`) runs in the `validate` phase of every build.
CodeQL scans the Java, TypeScript and workflow code on every pull request, and Dependabot
opens weekly update PRs for Maven, npm and GitHub Actions.

## Performance

Measured on 2026-11-27 on a laptop: Intel Core i9-14900HX (24 cores / 32 threads), 32 GB RAM,
Windows 11, JDK 26.0.2.1, PostgreSQL 18.7 in Docker Desktop. The backend ran as one instance
with default JVM settings and Hikari's default pool of 10 connections. These are local numbers
without network latency, so they show where the code stands, not what the free hosting plan
gives.

### SQL statements per request (N+1 check)

`QueryCountIntegrationTest` counts the SQL statements of each list and analytics endpoint
(Hibernate statistics) with 10 and with 20 rows of data, and fails if the count grows with the
data:

| Endpoint | Statements (10 rows) | Statements (20 rows) |
|---|---|---|
| `GET /api/classes` | 1 | 1 |
| `GET /api/classes/{id}/students` | 2 | 2 |
| `GET /api/quizzes` | 1 | 1 |
| `GET /api/assignments?classId=` | 2 | 2 |
| `GET /api/assignments/{id}/analytics` | 4 | 4 |
| `GET /api/assignments/{id}/question-stats` | 4 | 4 |

Lists are DTO projections in one query (Spring skips the count query when the page is not
full); the second statement is the ownership check of the class or assignment.

### Analytics queries (`EXPLAIN ANALYZE`)

[docs/perf/analytics-seed.sql](perf/analytics-seed.sql) fills an empty database with
100 teachers, 40,000 students, 5,000 assignments, 200,000 attempts and 2,000,000 answers.
[docs/perf/analytics-explain.sql](perf/analytics-explain.sql) runs `EXPLAIN (ANALYZE,
BUFFERS)` on the five queries behind the analytics and item-analysis endpoints for one
assignment of 40 students. Execution time, warm cache:

| Query | Without an index on `attempts.assignment_id` | With it (V1 migration) |
|---|---|---|
| Attempts of the assignment | 7.6 ms | 0.055 ms |
| Answers per question | 5.7 ms | 0.19 ms |
| Submitted count | 5.4 ms | 0.061 ms |
| Best / worst 27% (window function) | 5.8 ms | 0.23 ms |
| Wrong answers | 5.9 ms | 0.17 ms |

Without the foreign-key index every query is a parallel sequential scan of all 200,000
attempts and grows with the table; with it, each is an index scan plus a nested loop over the
unique `(attempt_id, position)` index of the answers. A composite index on
`(assignment_id, status) INCLUDE (score)` saved at most 0.03 ms, so it was not added.

### Question bank search (`EXPLAIN ANALYZE`)

Measured on 2026-12-01 on the same laptop.
[docs/perf/question-bank-seed.sql](perf/question-bank-seed.sql) fills an empty database
with one teacher at the limit (50 quizzes × 50 questions = 2,500) and 2,000 others with 100
questions each, 202,500 questions in all.
[docs/perf/question-bank-explain.sql](perf/question-bank-explain.sql) runs the queries of
`QuestionSearchRepository` for the teacher at the limit, and drops each index inside a
transaction that is rolled back. Median execution time of 7 warm runs:

| Query | Before | After |
|---|---|---|
| One teacher, text "phuong trinh": `tsvector` computed per row → stored generated column | 19.5 ms | 1.3 ms |
| One teacher, no filter: `ORDER BY q.id DESC` → quiz order | 56.7 ms | 1.2 ms |
| One teacher, text "phuong trinh": without → with the GIN index on `search_vector` | 0.8 ms | 1.3 ms |
| One teacher, tag "lớp 10": without → with the GIN index on `tags` | 1.2 ms | 1.2 ms |
| All 202,500 questions, "tich phan logarit" (1,887 rows): without → with the GIN index | 13.4 ms | 12.8 ms |
| All questions, tag "lớp 10" (67,500 rows): without → with the GIN index | 18.3 ms | 23.9 ms |

What the plans show:

- **Two changes mattered**, and neither was an index. Computing `to_tsvector(unaccent(...))`
  for every row costs 15 times more than reading the stored column. With `ORDER BY q.id DESC
  LIMIT 10`, PostgreSQL walked the primary key backwards through all 200,000 questions until it
  found this teacher's, which are the oldest. The quiz order starts from the
  `(owner_id, updated_at)` index of `quizzes` instead.
- **The GIN indexes are not used by the teacher's own search.** The `owner_id` index already
  narrows the search to 2,500 rows (the quiz limits cap it there), and filtering those is
  cheaper than reading the index. Over the whole table the planner does use them, but with
  prefix queries over short school terms and 3 parallel workers, a sequential scan of 200,000
  short rows is just as fast. They are kept for searches that are not limited to one teacher
  (for example a shared school bank); at this size they cost little on insert.

### Load tests (Gatling)

The simulations and how to run them are in [loadtest/README.md](../loadtest/README.md).

**200 students submit at the same moment** (save the last answer + submit, 400 requests;
8 runs, each on a freshly started backend):

| | Before | After `server.tomcat.accept-count: 1000` |
|---|---|---|
| Runs with failed requests | 5 of 8 (up to 9.75% of requests) | 0 of 8 |
| p95 (median of the runs) | 334 ms | 313 ms |
| p99 (median of the runs) | 476 ms | 450 ms |

The failures were `Connection refused`: 200 new connections in the same millisecond overflowed
Tomcat's default queue of 100 waiting connections while the JVM was still warming up. A pool
of 30 database connections instead of 10 did not change the response times, so the pool was
left at its default.

**Live quiz: 1 teacher, 50 players, 10 questions** (3 runs, 0 failed requests):

| | p50 | p95 | p99 |
|---|---|---|---|
| Player answers (`POST /answers`, 500 per run) | 6–9 ms | 57–83 ms | 76–95 ms |
| Player joins | 4–5 ms | 10–11 ms | 13–22 ms |
| Teacher opens a question (`POST /next`) | 4–5 ms | 48–56 ms | 48–56 ms |
| Push delay: state sent → received by a player | 4–5 ms | 34–47 ms | 48–98 ms |

Every answer is broadcast to all 50 players (2,500 messages per question). Each player got all
10 questions, and the room revealed the answer by itself as soon as the 50th player answered.
These numbers were measured while rooms still lived in the JVM's memory; they have not been
measured again since rooms moved to Redis (one more local round trip per change).
