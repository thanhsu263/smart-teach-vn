# Feature notes

How each feature works and why it was built that way. Back to the [README](../README.md).

## Authentication

Teachers sign up and sign in with email + password (BCrypt). Public sign-up always creates a
`TEACHER`; `ADMIN` accounts are created directly in the database. Emails are
stored lower-case, and a unique index on `lower(email)` makes the database reject two emails
that differ only in case.

| Endpoint | Description |
|---|---|
| `POST /api/auth/register` | Create an account and sign in (201) |
| `POST /api/auth/login` | Sign in (401 with the same message for unknown email and wrong password) |
| `POST /api/auth/refresh` | Rotate the refresh token, return a new access token |
| `GET /api/auth/providers` | `{"googleClientId": …}` for the login page; `null` hides the Google button |
| `POST /api/auth/google` | `{"credential": "<Google ID token>"}` → same response and cookie as login; 401 bad token, 409 email linked to another Google account, 503 not configured |
| `POST /api/auth/logout` | Revoke the refresh token and clear the cookie (204) |
| `POST /api/auth/forgot-password` | Mail a reset link; always 204, see [Password reset](operations.md#password-reset) |
| `POST /api/auth/reset-password` | Set a new password with the token from the link (204; 400 when invalid or expired) |
| `GET /api/me` | Current user (needs `Authorization: Bearer <access token>`) |
| `PUT /api/me/settings` | `{"emailNotifications": false}` turns off assignment mails, see [Background email](operations.md#background-email-and-scheduled-jobs) |
| `GET`/`PUT /api/admin/keep-alive` | Keep-alive switch, `ADMIN` only (403 for teachers), see [Deploy](operations.md#keep-alive-switch-admin) |

How it works:

- **Access token:** a JWT signed with HS256, valid for 15 minutes, returned in the response
  body. `sub` is the user id, the `role` claim becomes `ROLE_TEACHER` / `ROLE_ADMIN`. The
  frontend keeps it in memory only.
- **Refresh token:** 32 random bytes sent as an `HttpOnly` cookie limited to `/api/auth`,
  valid for 14 days. Only its SHA-256 hash is stored in `refresh_tokens`.
- **Rotation and reuse detection:** every refresh revokes the presented token and issues a
  new one in the same *family*. If a token that was already revoked is presented again, it
  was stolen or replayed, so the whole family is revoked and the user must sign in again.
  The revoke is a conditional `UPDATE … WHERE revoked_at IS NULL`, so two parallel refreshes
  with the same token cannot both succeed.
- **Frontend:** an axios interceptor catches `401`, calls `/api/auth/refresh` once (parallel
  requests share the same call) and retries the original request. On page load the session
  is restored from the refresh cookie.
- **Errors:** every error is an RFC 9457 `ProblemDetail`; validation errors include an
  `errors` map (field → message).

### Sign in with Google

The login and register pages load Google Identity Services and show its button when the
backend has a `GOOGLE_CLIENT_ID` (see [operations](operations.md#google-sign-in)). Google hands
the browser an *ID token* (a JWT signed by Google), which the frontend posts to
`/api/auth/google`. There is no OAuth redirect and no client secret: the backend only has to
check the token, and then signs the teacher in with its own tokens like a normal login.

- **Checking the token:** a `NimbusJwtDecoder` fetches Google's public keys
  (`https://www.googleapis.com/oauth2/v3/certs`, cached) and checks the RS256 signature,
  `exp`, the issuer (`accounts.google.com`) and that `aud` is our client ID. Without the
  audience check a token issued to any other website could be replayed here. A bad token is a
  `401`; when Google's keys cannot be fetched the answer is `503`.
- **Finding the account:** by `users.google_sub`, Google's stable account id (the email of a
  Google account can change). The first time, an account with the same email is linked, but
  only when Google says `email_verified`, so nobody can take over a teacher's account by
  creating a Google account with their address. If that account is already linked to a
  different Google account the answer is `409`. With no matching email a new `TEACHER` is
  created with Google's name and no password.
- **Accounts without a password:** `password_hash` is nullable, and a `CHECK` makes sure every
  user has a password or a Google id. Password login skips such accounts entirely: it would
  otherwise compare against the dummy hash used for unknown emails, whose plain text is in the
  source code. A Google-only teacher can add a password through *Forgot password*.
- **Tests:** a test configuration replaces Google with an RSA key of its own and signs tokens
  shaped like Google's; the verifier code under test is the real one.

## Classes and students

A teacher can have up to 20 classes and each class up to 100 students. Students have no
account: each one gets a personal **access code** (10 characters, e.g. `858PXU7TJ3`) that they
will use to open assignments.

| Endpoint | Description |
|---|---|
| `GET /api/classes?page=0&size=20` | My classes with student counts, newest first (max page size 100) |
| `POST /api/classes` | Create a class |
| `GET` / `PUT` / `DELETE /api/classes/{id}` | Read, rename, delete (students, assignments and results go with it) |
| `GET /api/classes/{id}/students` | Students in order, with the code hint only |
| `POST /api/classes/{id}/students` | Add many students at once: `{"names": ["An", "Bình"]}` → their codes |
| `POST /api/classes/{id}/students/import?dryRun=` | Add students from an `.xlsx` / `.csv` file, see [Excel import](#excel-import-and-export) |
| `PUT` / `DELETE /api/students/{id}` | Rename or remove a student |
| `POST /api/students/{id}/access-code` | Replace a student's code (the old one stops working) |

Design notes:

- **Ownership:** the app does not use PostgreSQL row-level security, so every query filters by
  `owner_id = current user`. Another teacher's class or student returns **404**, not 403, so
  ids of other teachers' data cannot be probed.
- **Access codes are shown once.** Only a SHA-256 hash and the last 4 characters (`code_hint`)
  are stored. SHA-256 instead of BCrypt because a code must be found by its hash in one
  indexed lookup; this is safe because codes are random (about 49 bits from an alphabet without
  look-alike characters such as `0/O`, `1/I/L`), not passwords chosen by people.
- **Bulk add** locks the class row (`PESSIMISTIC_WRITE`), so the 100-student limit and the
  positions stay correct when two requests arrive together.
- **Deletes** are done by the database with `ON DELETE CASCADE`: deleting a class removes its
  students, assignments and attempts; deleting a student removes that student's attempts.

## Quizzes

A quiz is one aggregate: quiz → questions → options / accepted answers. A teacher can have up to
50 quizzes, each with up to 50 questions.

| Kind | Rules |
|---|---|
| `single` | 2–6 options, exactly one correct |
| `multi` | 2–6 options, at least one correct |
| `true_false` | exactly 2 options, exactly one correct |
| `short_text` | no options, 1–10 accepted answers; `ignoreDiacritics` makes "Ha Noi" match "Hà Nội" |
| `essay` | no options and no accepted answers; marked by the teacher, cannot be played live (**409**) |

Every question has a time limit of 10, 20, 30, 60 or 90 seconds (default 20). Option labels and
accepted answers must be different from each other (ignoring case and surrounding spaces).

| Endpoint | Description |
|---|---|
| `GET /api/quizzes?page=0&size=20` | My quizzes with question counts, last edited first |
| `POST /api/quizzes` | Create a quiz with its questions |
| `GET` / `PUT` / `DELETE /api/quizzes/{id}` | Read, replace, delete |
| `POST /api/quizzes/{id}/duplicate` | Copy a quiz; the title gets the suffix `(bản sao)` |
| `POST /api/quizzes/import?dryRun=` | Create a quiz from the Excel template, see [Excel import](#excel-import-and-export) |

Design notes:

- **Save = replace.** `PUT` sends the whole quiz. The service locks the quiz row, deletes its
  questions in one statement (options and answers go with them by `ON DELETE CASCADE`) and
  inserts the new list. This is simpler than diffing questions, and positions always stay
  0, 1, 2… without gaps.
- **No N+1.** Reading a quiz takes exactly 3 queries however many questions it has: the quiz,
  questions with their options (`left join fetch`), then the accepted answers. Two collections
  are not fetched in one query because that multiplies rows (and Hibernate rejects two bags).
  An integration test counts the statements with Hibernate statistics.
- **Validation in two layers.** Bean Validation checks field sizes; `QuizRules` checks the rules
  per kind and returns every error with its path, e.g. `questions[1].options`, so the editor can
  show it next to the right question.
- **Deleting a quiz keeps assignments.** An assignment stores a JSON snapshot of the quiz when
  it is published, so deleting the quiz only clears `assignments.quiz_id`
  (`ON DELETE SET NULL`).

### Question bank

Every question can have up to 5 tags of up to 30 characters. Tags are stored trimmed and in
lowercase, so "Hình  Học" and "hình học" are one tag. The bank is every question in the
teacher's own quizzes; in the quiz editor, **Thêm từ ngân hàng** opens a search dialog.

| Endpoint | Description |
|---|---|
| `GET /api/question-bank?q=&kind=&tag=&page=0&size=10` | Search my questions; every filter is optional |
| `GET /api/question-bank/tags` | My 50 most used tags with their question counts |

Design notes:

- **Add = copy.** Adding a question copies it into the quiz being edited, and it is saved with
  that quiz. Editing it later never changes the quiz it came from, and deleting that quiz does
  not break this one. There is no shared question table to keep in sync.
- **Search without diacritics.** `questions.search_vector` is a generated column,
  `to_tsvector('simple', immutable_unaccent(prompt))`, with a GIN index. `unaccent` turns
  "phương trình" into "phuong trinh", so both spellings match. The `simple` configuration keeps
  words as they are: PostgreSQL has no Vietnamese dictionary, and Vietnamese words do not change
  form. A generated column needs an `IMMUTABLE` expression, and `unaccent()` is only `STABLE`
  (it finds its dictionary through `search_path`), so V8 wraps it in a function that names the
  dictionary.
- **Results while typing.** Each word becomes a prefix: "ĐẠO H" is searched as
  `'dao':* & 'h':*` and finds "Đạo hàm". The words are split in SQL after `unaccent()`, keeping
  only letters and digits, because `unaccent` maps some characters to punctuation (`ʼ` → `'`)
  that would break the `tsquery` syntax. Text with no letters finds nothing instead of
  returning an error.
- **Order.** Best match first (`ts_rank`), then the most recently edited quiz, each quiz in its
  own question order. Ordering by `questions.id` was about 50 times slower for a teacher who signed up
  early, see [Question bank search](testing.md#question-bank-search-explain-analyze).
- **Tags** are a `VARCHAR(30)[]` column filtered with `@>` (contains). A separate tags table
  would need a join and its own clean-up for at most 5 short labels per question.
- **3 queries per page.** One native query (`NamedParameterJdbcTemplate`, because the
  `WHERE` clause depends on the filters) returns the ids of the page. Then the questions with
  their options, the accepted answers and the quiz titles are loaded by id. The count query
  is skipped when the page is not full.

### AI question drafts

**Tạo bằng AI** on the quiz list opens a page where the teacher pastes a lesson (100–30 000
characters) or uploads a PDF (up to 2 MB), picks how many questions (1–20) and which kinds.
The AI only writes drafts: they open in the normal quiz editor, unsaved, and become a quiz only
when the teacher saves.

| Endpoint | Description |
|---|---|
| `GET /api/ai/quota` | `{enabled, used, limit}` for today |
| `POST /api/ai/generations` | JSON `{text, count, kinds}` or multipart `file` + `count` + `kinds`; **202** with the queued job |
| `GET /api/ai/generations/{id}` | The job: status, valid drafts, rejected drafts with reasons, error |
| `GET /api/ai/generations/{id}/events` | `text/event-stream`: an event `job` with the whole job on every change, closed when it is done or failed |

```
teacher ─POST─▶ GenerationService ─save job (queued)─▶ 202
                    │ executor (2 threads)
                    ▼
          QuestionGenerator.generate()   ← ClaudeQuestionGenerator | FakeQuestionGenerator
                    ▼
          DraftValidator (Bean Validation + QuizRules, same as a saved quiz)
                    ▼
          job done / failed ─SSE─▶ browser ─▶ review ─▶ quiz editor ─▶ POST /api/quizzes
```

Design notes:

- **Behind an interface.** `QuestionGenerator` has two implementations chosen by
  `AI_PROVIDER`. `ClaudeQuestionGenerator` uses the official Anthropic Java SDK with structured
  outputs, so the answer is parsed into Java records instead of free text; a PDF is sent as a
  document block. CI and tests use `FakeQuestionGenerator` and never call the real API; it
  always adds one broken draft so the rejection path is tested too.
- **The AI is not trusted.** Each draft is checked by `DraftValidator` with the same Bean
  Validation and `QuizRules` as a quiz the teacher saves, plus "only the kinds that were asked
  for". Drafts that fail are dropped and listed with their reasons; if none pass, the job
  fails. The system prompt tells the model that the material is content, not instructions.
- **Background job + SSE.** A call can take a minute, longer than a request should stay open,
  so `POST` returns 202 and a fixed pool of 2 threads runs the call (a burst waits in the
  queue instead of opening many paid calls). Progress is pushed with `SseEmitter`; every
  event carries the whole job, so a late or reconnected client still gets the right state.
  `EventSource` cannot send an `Authorization` header, so the frontend reads the stream with
  `fetch` and falls back to polling. Jobs left `queued` / `running` by a restart are marked
  failed on startup; jobs older than 7 days are deleted at 03:30 UTC.
- **Cost limits.** A daily quota per teacher counted from midnight in Vietnam (10, the shared
  demo account 2), plus a rate limit of 5 requests a minute. The API key only comes from the
  environment. Errors from the provider become one generic message; the details stay in the log.
- **Several instances.** An `SseEmitter` lives in the instance the browser is connected to,
  while the job may run on another one. So every job update is published on the Redis channel
  `ai:jobs`, and each instance forwards it to the emitters it holds for that job.

## Assignments

A teacher gives a quiz to a class as an assignment (up to 100 assignments per teacher). Its
status goes `draft` → `published` → `closed`.

| Endpoint | Description |
|---|---|
| `GET /api/assignments?classId=&page=0&size=20` | My assignments, optionally for one class |
| `POST /api/assignments` | Create a draft: class, quiz, title, description, `opensAt`, `dueAt`, `revealPolicy`, `timeLimitMinutes` (1–300, optional) |
| `GET` / `PUT` / `DELETE /api/assignments/{id}` | Read, edit, delete (attempts go with it) |
| `POST /api/assignments/{id}/publish` | Freeze the quiz into a snapshot and open the assignment |
| `POST /api/assignments/{id}/close` | Close early; attempts in progress are submitted and graded, students can no longer save |
| `GET /api/assignments/{id}/analytics` | Average score, correct rate per question, every student's status |
| `GET /api/assignments/{id}/question-stats` | Item analysis per question, see [Item analysis](#item-analysis) |
| `GET /api/assignments/{id}/results.xlsx` | Results as Excel: one row per student and a statistics sheet |

Students use the public endpoints, without an account:

| Endpoint | Description |
|---|---|
| `POST /api/public/assignments/{code}/start` | `{"accessCode": "..."}` → attempt token + questions (no answers) |
| `GET /api/public/attempts/{id}` | The attempt with the answers saved so far |
| `PUT /api/public/attempts/{id}/answers/{position}` | Save one answer (autosave); choices are option `id`s |
| `POST /api/public/attempts/{id}/submit` | Grade on the server and return the result |
| `GET /api/public/attempts/{id}/result` | Score and correct answers, when the reveal policy allows |
| `POST /api/public/attempts/{id}/tab-leaves` | Count one tab leave (`204`), see [Anti-cheat](#anti-cheat) |

Every `/attempts` call sends the token in the `X-Attempt-Token` header.

Student flow in the UI: the teacher copies the link `/s/{code}` from the assignment page; the
student opens it, types their personal access code, answers (each answer is saved as they go)
and submits. With `revealPolicy = immediate` they see the score and correct answers right away;
with `after_close` only after the due date or when the teacher closes the assignment.

Design notes:

- **Snapshot on publish.** Publishing copies the quiz into `assignments.quiz_snapshot` (JSONB).
  Editing or deleting the quiz later does not change an assignment students are already taking,
  and grading always uses the snapshot. After publishing, class and quiz cannot be changed.
- **One attempt per student.** A partial unique index on `(assignment_id, student_id) WHERE
  status = 'in_progress'` makes two parallel "start" requests unable to create two attempts.
  Starting again (e.g. on another device) reuses the attempt with a new token.
- **Attempt tokens** are random; only their SHA-256 hash is stored. A wrong assignment code,
  student code, attempt id or token always gives the same **404**, so none can be probed.
  When the teacher replaces a student's access code, the attempt in progress is invalidated.
- **Grading on the server only.** Students never receive `isCorrect` or accepted answers before
  submitting. `multi` needs exactly the correct set. `short_text` ignores case and extra spaces;
  with `ignoreDiacritics` it also removes accents (`java.text.Normalizer` + `đ → d`). Score =
  correct / total × 100, rounded to a whole number. Submitting twice returns the first result.
- **Time rules.** `dueAt` must be after `opensAt`. Saving or submitting before `opensAt`, after
  `dueAt` or after closing returns **409**.
- **End of an assignment.** When the deadline passes or the teacher closes it, attempts still
  in progress are submitted and graded on the answers saved so far, with `submitted_at` = the
  end time. A close does it in the same request; for a deadline `AssignmentDeadlineJob` does it
  within the hour. The teacher then gets one summary mail, see
  [Background email](operations.md#background-email-and-scheduled-jobs).
- **Retention.** `AttemptRetentionJob` runs every night at 03:00 UTC and deletes attempts (and
  their answers and uploaded files) started more than 90 days ago. The cron can be changed with `app.retention.cron`.

### Essays and file uploads

An `essay` question takes a text answer (up to 5000 characters) and/or up to 3 files per
question: JPEG, PNG, WEBP or PDF, at most 10 MB each.

```
browser ── POST /answers/{pos}/files {name, type, size} ──▶ backend: checks, saves a row,
        ◀─ {fileId, uploadUrl (5 min)} ─────────────────    signs a PUT URL
browser ── PUT uploadUrl (the file) ──────────────────────▶ R2 / RustFS (never through the backend)
browser ── POST /files/{fileId}/complete ─────────────────▶ backend: reads the size and the first
                                                             bytes from the store
```

| Endpoint | Description |
|---|---|
| `POST /api/public/attempts/{id}/answers/{position}/files` | `{fileName, contentType, size}` → `201` with a presigned upload URL |
| `POST /api/public/attempts/{id}/files/{fileId}/complete` | Check the uploaded object; `400` and deleted when it is not what was declared |
| `DELETE /api/public/attempts/{id}/files/{fileId}` | Remove a file before submitting (`204`) |
| `GET /api/assignments/{id}/attempts/{attemptId}` | Teacher: every answer of one attempt, with 15-minute download links for files |
| `PUT /api/assignments/{id}/attempts/{attemptId}/answers/{position}/review` | Teacher: `{correct, feedback}` for an essay |

Design notes:

- **Presigned URLs.** The 10 MB body never passes through the 512 MB backend container; the
  backend only signs URLs. The upload URL is bound to the declared `Content-Type` and
  `Content-Length`, so the browser cannot send something bigger than it announced.
- **The real file type is checked.** `complete` reads the object's size and its first bytes
  (magic numbers: `FF D8 FF`, `89 PNG`, `RIFF…WEBP`, `%PDF-`). A program renamed to `.png` is
  deleted with its row and gets **400**. The client's file name is cut to its last path part
  and only used in `Content-Disposition`; the object key is `attempts/{attemptId}/{uuid}`.
- **Private bucket.** Nothing is public. The teacher gets download URLs that expire after 15
  minutes and are signed with `Content-Disposition: attachment`, so a file is downloaded
  rather than rendered on the storage domain. Students cannot read files back, only list and
  delete their own before submitting; after submitting or closing every change is **409**.
- **`pending_review`.** Submitting an attempt with a non-empty essay sets the status
  `pending_review`: there is no score yet and the student sees "đang chấm". Each essay is
  marked pass / fail (`correct`) with optional feedback; when the last one is marked the attempt
  becomes `submitted` and gets its score with the usual formula. Marking again recomputes it.
  An empty essay is simply wrong and needs no review. Analytics count pending attempts as
  handed in, but the average only uses graded ones.
- **Cleanup.** `attempt_files.attempt_id` is `ON DELETE SET NULL`, so deleting attempts (the
  90-day retention job, a class, an assignment) never waits on the network. The nightly job
  then deletes the objects whose row lost its attempt, and uploads never completed after an
  hour, in batches of 100.
- **Limitation:** an essay is pass / fail, the same weight as any other question; partial
  marks are not supported.

R2 setup: create a bucket, an API token with *Object Read & Write* on it, set
`STORAGE_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com`, `STORAGE_REGION=auto`, and add
a CORS rule in the dashboard allowing `PUT` and `GET` from the frontend origin with header
`Content-Type`.

### Item analysis

`GET /api/assignments/{id}/question-stats` checks the quiz itself, the way teachers analyse a
test, using submitted attempts only:

| Field | Meaning |
|---|---|
| `correctRate` | Share of attempts that got the question right (difficulty); an empty answer counts as wrong |
| `discrimination` | (right in the top group − right in the bottom group) / group size, from −1 to 1. The groups are the 27% best and the 27% worst attempts by score. Near 1: strong students get it, weak ones do not. Near 0 or negative: the question does not measure what the test measures (often an unclear prompt or a wrong answer key) |
| `mostCommonWrongAnswer` | The wrong answer chosen most often and how many times: option labels, or the text typed |
| `tooHard` / `lowDiscrimination` | `correctRate` below 30% / `discrimination` below 0.2 (a common rule of thumb) |

With fewer than 10 submitted attempts a group would hold one or two students, so
`discrimination` is `null` and the UI shows "chưa đủ dữ liệu". The page lists the questions
from hardest to easiest and badges the flagged ones.

How it is computed
([`QuestionStatsService`](../backend/src/main/java/com/smartteach/assignment/service/QuestionStatsService.java)),
four queries whatever the class size:

- The groups are one native query in
  [`AttemptAnswerRepository`](../backend/src/main/java/com/smartteach/assignment/repository/AttemptAnswerRepository.java).
  A CTE numbers the submitted attempts with `ROW_NUMBER() OVER (ORDER BY score DESC, id)` and
  `COUNT(*) OVER ()`; the outer query joins the answers and counts per question with
  `COUNT(*) FILTER (WHERE …)` for all, `rank <= k` and `rank > total − k`. Ranking with
  `ROW_NUMBER` (ties broken by attempt id) keeps both groups exactly `k = round(0.27 × n)` big.
  `NTILE` cannot cut at 27%, and `PERCENT_RANK` puts equal scores in the same group, so with a
  class of 30 and scores in steps of 10 the groups would have different sizes.
- The most chosen wrong answer is counted in Java, because equal answers can be stored
  differently: `[2,0]` and `[0,2]` are the same multi choice, and "Bạch Mã" and " bach  ma" the
  same text once normalised like the grader does.

### Anti-cheat

Simple measures that make copying from a neighbour or googling under a timer harder, without
punishing anyone automatically:

- **Own order per attempt.** Starting an attempt stores a random `shuffle_seed`.
  [`AttemptOrder`](../backend/src/main/java/com/smartteach/assignment/service/AttemptOrder.java)
  shuffles the questions and the options of each question with `new Random(seed)` (Fisher–Yates),
  so reopening the page or switching devices shows exactly the same order, and nothing extra is
  stored per question. "Đúng / Sai" keeps its order. Each option is sent as `{id, label}` where
  `id` is its index in the quiz, and answers use these ids, so grading, analytics and the Excel
  export never depend on the shuffled place. Answers are still saved per quiz `position`.
- **Timer on the server.** With `timeLimitMinutes`, the attempt ends at
  `started_at + limit`. The view sends `timeUpAt` and the server's clock (`serverTime`), so the
  countdown does not trust the device clock. After `timeUpAt` + 5 seconds of grace (for a save
  that was already on its way) saving returns **409**. Submitting is still accepted and is dated
  `timeUpAt`; the browser submits by itself at 0, and attempts whose student left are submitted
  by the hourly `AssignmentDeadlineJob`.
- **Tab leaves.** The page reports `visibilitychange` → hidden while the attempt is in progress.
  The counter is increased in one SQL `UPDATE … SET tab_leaves = tab_leaves + 1 WHERE tab_leaves
  < 100`, so parallel reports never lose a count and a script cannot grow it without end. The
  teacher sees the number in the student list and in the Excel export ("Rời tab"); the score is
  never changed, because a tab leave can also be a phone call or a notification.

## Excel import and export

Teachers in Vietnam keep class lists and question banks in Excel, so they can bring them in
instead of typing. Templates are in [docs/templates](templates):

| File | Use |
|---|---|
| [student-list-template.xlsx](templates/student-list-template.xlsx) | Class list with `STT` and `Họ và tên` columns; title rows above the header are fine |
| [student-list-example.csv](templates/student-list-example.csv) | The same list as CSV (UTF-8; comma, semicolon or tab separated) |
| [quiz-template.xlsx](templates/quiz-template.xlsx) | One question per row: kind, prompt, answers A–F, correct letters (`A` or `A,C`), seconds, `x` to ignore accents; a second sheet explains each column |

| Endpoint | Description |
|---|---|
| `POST /api/classes/{id}/students/import` | Multipart `file`; `?dryRun=true` returns the names found and saves nothing (200), otherwise the new students with their codes (201) |
| `POST /api/quizzes/import` | Multipart `file` and optional `title` (default: the file name); `?dryRun=true` returns the questions read |
| `GET /api/assignments/{id}/results.xlsx` | Sheet `Kết quả`: per student status, score, submit time, tab leaves and ✓ / ✗ per question; sheet `Thống kê`: counts, average / highest / lowest score, correct rate per question |

In the UI: "Nhập từ file" on the class page, "Nhập từ Excel" on the quiz list (opens the new
quiz in the editor) and "Xuất Excel" on a published assignment. Each import shows a preview and
saves only after the teacher confirms.

Design notes:

- **All or nothing.** Every row is checked first. If any row is wrong the answer is **400** with
  a `rowErrors` list (`row`, `field`, `message`, where `row` is the number Excel shows) and
  nothing is saved. Quiz rows go through the same Bean Validation and `QuizRules` as the editor,
  so a question that the editor refuses cannot be imported either.
- **The content decides the type, not the extension.** The first bytes must be a ZIP (`.xlsx`)
  or valid UTF-8 text with no control bytes except tab and line breaks (`.csv`, student lists only). Old `.xls`, `.docx`
  renamed to `.xlsx`, images and windows-1258 text are refused with a clear message.
- **Limits against large and hostile files.** 2 MB per upload (**413** above that); for `.xlsx`
  at most 100 ZIP entries and 20 MB once unzipped, checked by reading the ZIP before POI opens
  it, so a zip bomb is stopped early; at most 30 columns, 110 filled rows for a student list (100
  students per class) and 50 questions per quiz.
- **Cells are read as text** with `DataFormatter`, so `001` or a date stays what the teacher sees.
  On export student names are written as text cells, so a name starting with `=` never becomes a
  formula.
- **Export streams.** `SXSSFWorkbook` keeps only 100 rows in memory and writes the rest to a
  temporary file that is deleted afterwards. The data is loaded before the first byte is sent,
  so an unknown or foreign assignment still gets a normal **404**.

## Live quiz

The teacher starts a game from a quiz ("Chơi trực tiếp") and projects `/live/{pin}`. Students
open `/play`, type the PIN and a nickname, and play on their phones. A game goes
`lobby` → `question` → `reveal` → … → `ended`.

Teacher endpoints (signed in):

| Endpoint | Description |
|---|---|
| `POST /api/live` | `{"quizId": 1}` → a new room with a 6-digit PIN (ends the teacher's previous game) |
| `GET /api/live/{pin}` | Room state |
| `POST /api/live/{pin}/next` | Start → reveal the answer → next question → … → final ranking |
| `POST /api/live/{pin}/end` | End now |
| `DELETE /api/live/{pin}/players/{playerId}` | Remove a player (their nickname stays taken) |

Player endpoints (no account; after joining, send `X-Player-Token`):

| Endpoint | Description |
|---|---|
| `GET /api/public/live/{pin}` | Room state, without the correct answer while a question is open |
| `POST /api/public/live/{pin}/players` | `{"nickname": "An"}` → player id + token (only in the lobby) |
| `GET /api/public/live/{pin}/me` | My score and whether I answered the current question (after a reload) |
| `POST /api/public/live/{pin}/answers` | `{"position": 0, "answer": 1}`, one answer per question |

Clients subscribe to `/topic/live/{pin}` on the STOMP endpoint `/ws` and receive the full room
state after every change.

Design notes:

- **In Redis, not in the database.** A game lasts a few minutes and needs no history, so rooms
  are not tables. Each room is one Redis hash (`live:room:{pin}`) with the room as JSON and its
  version, and it expires on its own: 15 minutes after the game ended (for the final ranking),
  3 hours when idle. Any backend instance can serve any request, see
  [Several instances](#several-instances).
- **REST for commands, WebSocket only for pushes.** Joining and answering are normal HTTP
  requests with validation, `ProblemDetail` errors and the same security as the rest of the
  API. The broker only sends: an interceptor rejects every `SEND` frame and any subscription
  other than `/topic/live/{6 digits}`.
- **Full state + version.** Each push is the whole state with an increasing `version`, so a
  client never applies an older state that arrives late, and after a reconnect it simply loads
  the state again over REST.
- **Server-side time.** The server records when a question opened and when each answer
  arrived, and closes the question with a timer at `endsAt` (or as soon as every player has
  answered). Clients only show a countdown, corrected by the server's clock (`serverTime`).
- **Scoring.** A right answer gives 500–1000 points: `1000 × (1 − 0.5 × responseTime / timeLimit)`,
  so a correct answer is always worth at least half; a wrong or missing answer gives 0.
  Grading reuses the assignment rules (`multi` needs the exact set, `short_text` can ignore
  accents). Equal scores share a rank (1, 1, 3).
- **Nicknames** are trimmed, 1–20 characters without control characters, unique in the room
  ignoring case; a room holds up to 50 players. Player tokens are random and only their
  SHA-256 hash is kept.
- **Hidden answers.** While a question is open, the state contains only the prompt and the
  option labels; the correct options, accepted answers and per-option counts appear in the
  reveal phase.

### Several instances

Rooms used to be Java objects in one JVM with `synchronized` methods, which only works with one
backend. Now no instance keeps a room of its own:

```mermaid
flowchart LR
    T[Teacher] & P[Players] --> N[nginx<br/>round robin]
    N --> A[backend-a] & B[backend-b]
    A & B -->|1. load room + version<br/>3. Lua: save if version unchanged, PUBLISH| R[(Redis)]
    R -->|channel live:states| A & B
    A & B -->|STOMP /topic/live/pin| T & P
```

- **Optimistic locking instead of a lock.** A change loads the room, applies the same rules as
  before (`LiveRoom` is still plain Java with unit tests), and saves it with a Lua script
  ([`live_room_save.lua`](../backend/src/main/resources/redis/live_room_save.lua)) that checks the
  version is unchanged. If another instance saved first, the change is redone on the fresh
  room (up to 50 times, with a short random wait). This is JPA's `@Version`, applied to Redis.
  A lock with `SET NX` would also work, but a crashed instance would hold the room until the
  lock expires, a slow change could outlive its lock, every change pays two more round trips,
  and waiting for a busy lock needs a retry loop anyway. With a version check nobody holds
  anything, and a broken rule (409, 400) saves nothing. The cost is redone work under heavy
  contention: in the test, 30 players join and answer at the same moment through two instances
  and every one counts.
- **Save and publish in one step.** The script that saves the room also `PUBLISH`es the new
  state on `live:states`. Redis runs a script atomically, so states are published in version
  order. Every instance listens on one thread (to keep that order) and pushes the state to its
  own STOMP subscribers.
- **Pub/sub instead of a STOMP broker relay.** The other option is an external broker
  (RabbitMQ with the STOMP plugin) that every instance relays to. It brings features the game
  does not use (acks, durable queues, user destinations) and one more server to host, while
  Redis is already needed for the rooms. With pub/sub each instance keeps Spring's simple
  in-memory broker and only learns about changes from Redis. A message missed during a
  restart does no harm: the next state carries everything, and a client loads the state again
  after reconnecting.
- **The timer runs once.** Opening a question adds `pin:position` to the sorted set
  `live:deadlines`, scored by its end time. Every instance looks for due questions every
  500 ms, and `ZREM` decides who closes one: only the instance whose `ZREM` returned 1 goes
  on. A question still closes when the instance that opened it is gone, at most 500 ms late,
  and closing an already revealed question changes nothing. ShedLock (used for the other
  jobs) would take a database row lock twice a second, more work than the job itself.
- **One JSON value per room, not a hash per player and a sorted-set leaderboard.** A room holds
  at most 50 players and a few questions, so it is a few kilobytes to read and write whole,
  and all rules stay in one Java class. Splitting it would make answers cheaper under
  contention but would move rules such as auto-reveal and ranking with ties into Lua.
- **Counting rooms.** The 200-room limit and the `smartteach_live_rooms_open` gauge read the
  sorted set `live:rooms`: the save script removes a room when its game ends and otherwise
  scores it by its expiry time, so idle rooms that expired are not counted either.

## Classroom tools

`/tools` is open to everyone: a teacher can project it in class without signing in. Seven tools
are built in: a name picker wheel, random groups, a countdown and stopwatch, a noise meter,
a seating plan, dice / coin / number draw, and a QR code maker.

| Endpoint | Description |
|---|---|
| `GET /api/public/tools` | Enabled tools in order; tools the caller may not use come back `locked` without their URL |
| `GET`/`POST /api/admin/tools` | All tools (also turned-off ones) / add a link or embed tool (201) |
| `PUT`/`DELETE /api/admin/tools/{id}` | Rename, change access, turn on or off (409 when changed elsewhere) / delete a link or embed (built-in tools can only be turned off) |
| `PUT /api/admin/tools/order` | `{"ids": [...]}` with every tool once |
| `GET`/`PUT /api/admin/settings` | `{"userToolsEnabled": true}`, the switch that will let teachers add their own tools |

How it works:

- **Everything runs in the browser.** The class list, the timer and the seating plan are kept in
  `localStorage`; nothing is sent to the server. The noise meter reads the microphone with the
  Web Audio API (RMS of the waveform in decibels) and records nothing. The QR code is drawn
  on a canvas.
- **A registry in the database, the code in the frontend.** The `tools` table holds the order,
  the name and who may use each tool. A `built_in` row points to a React component by its slug;
  each component is a lazy chunk, so the QR library loads only on the QR page. The frontend
  keeps a copy of the built-in list and shows it while the free-tier backend is still waking
  up.
- **Access:** `public` (anyone), `account` (signed in) or `pro` ([Pro plan](#pro-plans) or
  admin). A locked built-in tool is hidden by the frontend
  only, since its code is public anyway. For a locked link or embed the server leaves out
  the URL.
- **Links and embeds** must be `https://`. An embed is shown in a sandboxed iframe with
  `referrerpolicy="no-referrer"`. Only hosts in `TOOLS_EMBED_HOSTS` may be embedded, so an
  admin cannot frame an arbitrary page by mistake.

## Pro plans

The free plan has everything needed to teach. Pro adds convenience around the classroom tools:
saving a tool's names and settings to the account, filling the name list from one of the
teacher's classes, and the tools an admin marked `pro`.

| Endpoint | Description |
|---|---|
| `GET /api/public/billing/plans` | Plans and prices, and `checkoutEnabled` (whether a payment gateway is on) |
| `POST /api/billing/orders` | `{"plan": "pro_month" \| "pro_year"}` → a pending order with its `checkoutUrl` (201; 503 without a gateway) |
| `GET /api/billing/orders`, `GET /api/billing/orders/{code}` | My orders, newest first / one order (404 for someone else's) |
| `POST /api/billing/orders/{code}/fake-pay`, `/cancel` | Fake gateway only: pay or cancel a pending order (409 when it is not pending or older than an hour) |
| `GET /api/admin/users?q=` | Search users by email or name, with their Pro status |
| `POST`/`DELETE /api/admin/users/{id}/pro` | `{"days": 30}` adds days of Pro / ends Pro now |
| `GET`/`PUT /api/tools/{slug}/data` | A Pro user's saved data for one tool, `{"data": {...}, "version": n}` (403 without Pro, 409 when saved elsewhere, 413 above 64 KB) |

How it works:

- **Pro is a date, not a flag.** `users.pro_until` is the end of the plan; a user has Pro while it
  is in the future, and admins always have it. `/api/me` returns `pro` and `proUntil`, and the
  server checks the database on each request instead of putting Pro in the JWT, so a grant or
  a revoke works at once.
- **Buying again adds days.** Paying runs one `UPDATE ... SET pro_until = greatest(pro_until,
  now()) + days`, so a renewal before the end loses nothing and two payments at the same time
  cannot overwrite each other.
- **An order is paid once.** Paying locks the order row (`SELECT ... FOR UPDATE`) and checks it is
  still `pending` and less than an hour old. A real gateway's webhook would call the same
  `confirmPaid` method, so a retried webhook cannot give Pro twice.
- **The fake gateway** stands in for a payment provider: `/billing/checkout/{code}` shows the
  order and a "Pay" button, and no money moves. It is on locally and in tests
  (`BILLING_FAKE_GATEWAY`) and off in production unless turned on for the demo. Without a
  gateway an admin grants Pro by hand; each grant is kept in the user's order history as a
  0đ order.
- **Saved tools** copy the tool's own `localStorage` keys (for example the shared name list and
  the spinner's settings) into a JSONB column, one row per user and tool, with a version for
  optimistic locking. Opening a save writes the keys back and remounts the tool.
- **"Lấy từ lớp"** reads the teacher's own classes and students through the existing class API;
  only the button is Pro, since the data is already the teacher's.
- **Document Q&A** is Pro too, see [Chatbots](#chatbots-rag).

## Chatbots (RAG)

Two assistants answer only from a given set of texts and cite them, so a teacher can check every
answer:

- **The help bot** (the "Trợ lý" button in the corner of every teacher page and of `/tools`) is
  public and answers from the app's guide, the Markdown pages in
  [`backend/src/main/resources/help`](../backend/src/main/resources/help).
- **Document Q&A** (`/documents`, Pro) answers from the teacher's own uploads: school rules,
  lesson plans, a syllabus. Up to 20 documents of at most 100,000 characters each, pasted or
  uploaded as `.txt`, `.md` or Word `.docx` (PDF is not supported yet).

| Endpoint | Description |
|---|---|
| `GET /api/public/help/status` | `{"enabled": true}` when the chatbots are configured; the frontend hides the button otherwise |
| `POST /api/public/help/chat` | `{"messages": [{"role": "user", "content": "..."}]}` → `{"answer", "sources": [{"number", "title", "excerpt"}]}` |
| `GET /api/documents` | My documents with the limits and `enabled` |
| `POST /api/documents` | JSON `{"title", "text"}` or multipart `file` (+ optional `title`), 201 (403 without Pro, 409 at 20 documents, 413 over 100,000 characters) |
| `DELETE /api/documents/{id}` | Delete a document (404 for someone else's; works after Pro ends) |
| `POST /api/documents/chat` | Same as the help chat, over my documents (403 without Pro) |

How it works:

- **Adding a text.** The text is cut into chunks of about 1,000 characters that overlap by 150,
  each cut at a paragraph, line or sentence end where possible. Each chunk, prefixed with the
  document title, is turned into a 1024-number vector by [Voyage AI](https://www.voyageai.com)
  (`voyage-4`) and stored in PostgreSQL with the [pgvector](https://github.com/pgvector/pgvector)
  extension. The API call happens outside the database transaction, so a slow provider does not
  hold a connection.
- **Answering.** The question is embedded too, and one SQL query takes the 5 chunks with the
  smallest cosine distance (`ORDER BY embedding <=> ?`), only among the caller's documents or
  only in the guide. Claude gets those chunks as numbered sources and is told to answer from
  them alone, cite them as `[1]`, `[2]`, say so when the answer is not there, and treat the
  sources as data, not instructions. The response carries the chunks too, so the UI shows
  where each `[n]` comes from.
- **No history on the server.** The browser sends the last 10 messages; the server checks that
  they alternate and end with a question of at most 1,000 characters.
- **The guide stays in step with the code.** On startup each help page is compared by SHA-256
  with what is stored and embedded again only when its text or the embedding model changed, so a
  normal restart makes no API call. A PostgreSQL advisory lock stops two instances from loading
  it at the same time.
- **Uploads are checked.** `.txt` and `.md` must be UTF-8; a `.docx` is read with Apache POI after
  counting its unzipped size, so a small zip bomb cannot fill the memory.
- **Cost control.** Every question is a paid API call, so the help bot is rate-limited per IP and
  document chat and uploads per teacher ([rate limits](operations.md#rate-limits)). With
  `RAG_EMBEDDINGS=fake` (tests, local UI work) vectors are word hashes and nothing leaves the
  machine; with it empty both chatbots are off.

## UI

The frontend uses no UI kit: a small set of components written for this project on top of
Tailwind CSS. The layout of the landing page borrows ideas from the Hopewell template
(ThemeWagon) and the teacher shell from Modernize (AdminMart); no code, images or text were
taken from either (see [Credits](../README.md#credits)).

- **Design tokens:** colours, shadows, radii and type sizes come from the Figma design and live
  in one Tailwind `@theme` block ([`frontend/src/index.css`](../frontend/src/index.css)), so
  pages use names like `bg-primary` or `text-ink-muted` instead of raw colours. The font is Be
  Vietnam Pro, self-hosted with only the Latin and Vietnamese subsets.
- **Public landing page at `/`:** hero, real numbers (question types, class size), "why" and
  "how it works" sections and a final call to action, with a sticky header, a sticky button
  bar on phones and a back-to-top button. No WebGL or scroll library: the page uses the
  browser's own scrolling, and motion is CSS scroll-driven animation. On screens from 1024 px a
  paper plane sticker rides a dashed line down the right edge as the page scrolls and lands at the
  bottom; it follows the scroll through a small spring written in the component, not a library.
- **Brand:** the SmartTeachVN mark (a white paper plane in a blue tile) is one inline SVG used in
  the landing header and footer, the teacher shell and the sign-in pages, and is also the favicon.
- **Paper plane loader:** sign-in, the pricing page, opening a live quiz room and AI question
  generation show a paper plane that flies in, loops while the request runs and flies out. It
  appears only if the wait lasts more than 400 ms. With reduced motion the plane stays still.
- **Teacher shell:** a sidebar grouped into teaching, tools and account, with a "Pro" card at
  the bottom, and a header with the account menu. Below 60rem the sidebar becomes a drawer.
  Every page starts with the same `PageHeader`, and content sits in `DashboardCard` panels
  (title, description, actions, then the body or a full-width table or list).
- **Dashboard (`/dashboard`):** the page after signing in. Four counts (classes, students,
  open assignments, answers waiting for grading) come from one request,
  `GET /api/dashboard/summary`, next to the five newest assignments and shortcuts to the
  common next steps.
- **Every data view has four states:** a skeleton while loading, an empty state with the next
  action, an error with a retry button, and the data. When the first load or a sign-in takes
  more than a few seconds (the free backend is waking up), a hint explains the wait instead
  of an endless spinner.
- **Phones first for students:** the student and live quiz pages are designed at 375 px wide
  with large touch targets and keep their own simple layout, without the teacher shell.
- **No surprises:** destructive actions (delete, submit, end a live game) ask for
  confirmation in an accessible native `<dialog>`.
- **Routes are code-split**, so a student opening an assignment link does not download the
  teacher pages or the landing page.

Lighthouse (production build, simulated mobile throttling at 375 px, desktop preset at
1280 px, median of 3 runs), before → after the redesign:

| Page | Performance 375 px | Performance 1280 px | Accessibility | JS loaded (gzip) | CSS (gzip) |
|---|---|---|---|---|---|
| Landing `/` (new) | 100 | 99 | 100 | 13.4 KB page chunk | |
| Login | 94 → 95 | 100 → 100 | 100 → 100 | 184.9 → 185.8 KB | 8.2 → 10.7 KB |
| Classes | 97 → 94 | 100 → 100 | 100 → 100 | 187.4 → 188.5 KB | 8.2 → 10.7 KB |
| Student assignment | 96 → 96 | 100 → 100 | 100 → 100 | 184.9 → 185.8 KB | 8.2 → 10.7 KB |

All JavaScript of the app outside the landing page grew from 273.9 to 279.8 KB gzip (+5.9 KB).
The landing page adds its own 13.4 KB chunk, which only visitors of `/` download. It used to
load a 3D scene (three.js, 168 KB) and smooth scrolling (Lenis, 6.2 KB); both were removed so the
hero can follow the Figma design. The hero is now four scenery layers, a cloud layer and a sun,
all inline SVG drawn from the Figma vectors and moved by CSS scroll-driven animations. Below the hero the page is one sky painted on `<main>`: each section has
its own slice of gradient and two cloud layers that drift at different speeds, a cloud sea under
the stats band, a dusk band into the full-width night of the live quiz section, a dawn band out
of it, and four mountain ranges that rise into the footer. Those layers are 6.7 KB of SVG files
plus inline SVG, and the Lighthouse numbers above were measured before them.

The depth goes on past the hero: each section's far clouds move 16vh and near clouds 8vh against
the page while they cross the screen (`view()` timeline), and the cloud sea, dusk and dawn bands
rise a little faster than the page (phones get half of that). The cloud sea starts at the bottom
edge of the hero, so the whole hero scene shows and only its cloud tops reach a few pixels up. The
sun is painted after the sky clouds, so no cloud hides a ray, sits fully below the fixed nav,
and does not move while the hero scrolls away, so it never slides under the nav. With
`prefers-reduced-motion` nothing moves.

**First screen budget (≤ 250 KB):** everything the landing page downloads before the first
scroll, counted together: HTML, JavaScript and CSS (gzip), fonts and images. Measured on the
production build in headless Chrome with the API blocked:

| | Before | After |
|---|---|---|
| 1440 × 900 | 524.7 KB | 238.6 KB |
| 375 × 812 | 389.2 KB | 238.6 KB |
| LCP element | a hero layer image (1440), hero text (375) | the heading (1440), hero text (375) |

What changed:

- **Every page is a lazy route,** login and register included, and so is the teacher shell. The
  main bundle holds React, the router, the session and the loader; forms (react-hook-form, zod)
  and the app shell are downloaded only when a page needs them.
- **Hero layers are inline SVG** instead of WebP in three sizes: about 22 KB gzip inside the
  landing chunk instead of 160 KB of images at 1440 px, sharp at every width. They are inline,
  not `<img>`, so Chrome does not pick a layer (or the cloud sea) as the LCP element.
- **Be Vietnam Pro is self-hosted without hinting** (`src/assets/fonts`, OFL 1.1, licence next to
  the files): 51 KB for three weights instead of 99 KB, split into Latin and Vietnamese files with
  `unicode-range` and `font-display: swap`.
- The screenshot of assignment analytics further down is `loading="lazy"`. At 1440 px Chrome
  still fetches it early (47.7 KB) because it is within the browser's lazy-load distance; it is
  not part of the first screen.
