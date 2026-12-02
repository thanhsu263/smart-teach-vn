# SmartTeach

[![CI](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/ci.yml/badge.svg)](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/ci.yml)
[![Coverage](https://raw.githubusercontent.com/thanhsu263/smart-teach-vn/badges/jacoco.svg)](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/ci.yml)
[![CodeQL](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/codeql.yml/badge.svg)](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/codeql.yml)

SmartTeach helps Vietnamese high-school teachers manage classes, build quizzes and give them
to a class as assignments. Students do not need an account: each one gets a personal access
code, opens the link the teacher shares, answers (autosaved) and gets graded on the server.
The teacher sees the average score, who has not started yet and an item analysis of every
question: how hard it was, whether it separated strong from weak students, and the wrong
answer chosen most often. In class, the teacher can also run a quiz as a **live game**: students join with a
6-digit PIN and a nickname, and answers and rankings update on every screen in real time.

It is a portfolio project for a Java backend internship: a Spring Boot REST API with JWT
auth, PostgreSQL + Flyway, integration tests on a real database (Testcontainers) and a React
frontend. The UI is in Vietnamese; code, API and docs are in English.

**Live demo:** https://smart-teach-vn.vercel.app · **API docs:**
https://smartteach-api.onrender.com/swagger-ui.html

To look around without registering, press **Dùng tài khoản demo** on the login page. The demo data is recreated every time the backend starts, so
feel free to change anything.

> The demo runs on free plans. The backend sleeps after 15 idle minutes, so the first request
> after a quiet period can take 2–3 minutes while the backend and the database wake up; after
> that it responds normally.

## Screenshots

Teacher pages on a laptop (1280×800):

<table>
  <tr><th>Assignment analytics</th><th>Quiz editor</th></tr>
  <tr><td><img src="docs/screenshots/assignment-analytics.png" alt="Assignment analytics" width="390"></td><td><img src="docs/screenshots/quiz-editor.png" alt="Quiz editor" width="390"></td></tr>
  <tr><th>Class and student codes</th><th>Assignments</th></tr>
  <tr><td><img src="docs/screenshots/class-detail.png" alt="Class and student codes" width="390"></td><td><img src="docs/screenshots/assignments.png" alt="Assignments" width="390"></td></tr>
  <tr><th>Live quiz: lobby (teacher)</th><th>Live quiz: answers revealed (teacher)</th></tr>
  <tr><td><img src="docs/screenshots/live-host-lobby.png" alt="Live quiz: lobby (teacher)" width="390"></td><td><img src="docs/screenshots/live-host-reveal.png" alt="Live quiz: answers revealed (teacher)" width="390"></td></tr>
</table>

Student pages and the phone layout (375×812):

<table>
  <tr><th>Student answering</th><th>Student result</th><th>Login with the demo button</th></tr>
  <tr><td><img src="docs/screenshots/student-attempt.png" alt="Student answering" width="250"></td><td><img src="docs/screenshots/student-result.png" alt="Student result" width="250"></td><td><img src="docs/screenshots/login-mobile.png" alt="Login with the demo button" width="250"></td></tr>
  <tr><th>Live quiz: student answering</th><th>Live quiz: student after the reveal</th><th>Navigation drawer</th></tr>
  <tr><td><img src="docs/screenshots/live-player-question.png" alt="Live quiz: student answering" width="250"></td><td><img src="docs/screenshots/live-player-reveal.png" alt="Live quiz: student after the reveal" width="250"></td><td><img src="docs/screenshots/mobile-menu.png" alt="Navigation drawer" width="250"></td></tr>
</table>

## UI

The frontend uses no UI kit: a small set of components written for this project on top of
Tailwind CSS.

- **Design tokens:** colours, shadows and type sizes come from the Figma design and live in
  one Tailwind `@theme` block ([`frontend/src/index.css`](frontend/src/index.css)), so pages
  use names like `bg-primary` or `text-ink-muted` instead of raw colours. The font is Be
  Vietnam Pro, self-hosted with only the Latin and Vietnamese subsets.
- **Every data view has four states:** a skeleton while loading, an empty state with the next
  action, an error with a retry button, and the data. When the first load or a sign-in takes
  more than a few seconds (the free backend is waking up), a hint explains the wait instead
  of an endless spinner.
- **Phones first for students:** the student and live quiz pages are designed at 375 px wide
  with large touch targets; the teacher pages collapse the sidebar into a drawer.
- **No surprises:** destructive actions (delete, submit, end a live game) ask for
  confirmation in an accessible native `<dialog>`.
- **Routes are code-split**, so a student opening an assignment link does not download the
  teacher pages.

Lighthouse (production build, simulated mobile throttling, median of 3 runs):

| Page | Performance (375 px / 1280 px) | Accessibility |
|---|---|---|
| Login | 96 / 100 | 100 |
| Student assignment | 96 / 100 | 100 |

## Features

- **Auth:** register / login, 15-minute JWT access token, rotating refresh token in an
  `HttpOnly` cookie with reuse detection, roles `TEACHER` / `ADMIN`.
- **Classes and students:** add many students at once; each gets a one-time-shown access code.
- **Quizzes:** five question kinds (single, multiple, true/false, short text with
  accent-insensitive matching, essay), validated per kind, duplicate a quiz.
- **Essays and file uploads:** students write an answer or attach photos / PDFs, uploaded
  straight to private object storage (Cloudflare R2) through presigned URLs; the teacher marks
  each essay and leaves feedback, see [Essays and file uploads](#essays-and-file-uploads).
- **Question bank:** tag questions and search all of your quizzes, typed with or without
  diacritics (PostgreSQL full-text search with `unaccent`), then add a copy to the quiz being
  edited, see [Question bank](#question-bank).
- **AI question drafts:** paste a lesson or upload a PDF, Claude writes draft questions in a
  background job with progress over SSE, every draft goes through the same per-kind rules as a
  hand-written question, and the teacher reviews and edits them before saving, see
  [AI question drafts](#ai-question-drafts).
- **Assignments:** publish freezes a snapshot of the quiz, students take it with their code,
  answers autosave, grading happens on the server, results are revealed immediately or after
  closing, per-question analytics.
- **Basic anti-cheat:** each attempt gets its own question and option order (stable when
  reopened), an optional time limit counted by the server, and a tab-leave count the teacher
  can see, see [Anti-cheat](#anti-cheat).
- **Item analysis:** per question the correct rate (difficulty), the discrimination index (top
  27% vs bottom 27%, native SQL with window functions) and the most chosen wrong answer; the UI
  flags questions that are too hard or do not separate students.
- **Live quiz:** the teacher projects a game, students join from their phones with a PIN and a
  nickname, points depend on correctness and speed; state is pushed over WebSocket (STOMP).
  Rooms live in Redis, so the backend can run as several instances behind a load balancer.
- **Deadlines and email:** attempts left in progress are submitted and graded when the
  assignment ends; the teacher gets a reminder 24 hours before the deadline and a summary when
  it ends, sent through a transactional outbox with retries (can be turned off per account).
- **Excel import / export:** import a student list (`.xlsx` or `.csv`) or quiz questions from
  a template with a preview first, and download an assignment's results as `.xlsx`, see
  [Excel import and export](#excel-import-and-export).
- **Data retention:** a nightly job deletes student attempts older than 90 days.
- **Security & operations:** rate limits, password reset by email, optimistic locking,
  request ids with JSON logs and Prometheus metrics, see
  [Security & operations](#security--operations).

## Tech stack

- **Backend:** Java 26, Spring Boot 4.1 (Web MVC, Security, OAuth2 Resource Server for JWT,
  Data JPA, Validation, Actuator, WebSocket + STOMP), Flyway, MapStruct, Lombok, springdoc-openapi
- **Database:** PostgreSQL 18 (Neon in production); Redis 8 for live quiz rooms, rate limits
  and pub/sub between instances (Render Key Value in production)
- **Tests:** JUnit 5, Mockito, Testcontainers (real PostgreSQL and Redis), JaCoCo, ArchUnit, Gatling
  (load tests)
- **Frontend:** React + Vite + TypeScript, React Router, TanStack Query, Tailwind CSS,
  react-hook-form + zod, axios, @stomp/stompjs
- **CI / deploy:** GitHub Actions (build, Checkstyle, CodeQL, Dependabot), Docker, Render
  (backend), Vercel (frontend)

## Architecture

```mermaid
flowchart LR
    B[Browser] -->|pages| V[Vercel<br/>React build]
    B -->|/api/*| V
    V -->|rewrite /api/*| R[Render<br/>Spring Boot in Docker]
    B -.->|WebSocket /ws<br/>live quiz only| R
    R -->|JDBC + Flyway| S[(Neon<br/>PostgreSQL)]
    R -->|live rooms, rate limits,<br/>pub/sub| K[(Render Key Value<br/>Redis)]
```

Vercel serves the frontend and forwards `/api/*` to the backend, so the browser talks to one
site. The refresh cookie is then a first-party cookie and works with `SameSite=Lax`, even in
browsers that block third-party cookies. Vercel rewrites cannot carry WebSockets, so the live
quiz connects to the backend's `/ws` directly (`VITE_WS_URL`); that needs no cookie.

The backend is split by feature (`auth`, `user`, `classroom`, `quiz`, `assignment`, `live`, `common`),
each with `controller / service / repository / entity / dto / mapper`. The database schema and
its rules are described in [docs/erd.md](docs/erd.md).

## Run locally

Requirements: Docker. For development also JDK 26 and Node 24.

```bash
git clone https://github.com/thanhsu263/smart-teach-vn.git
cd smart-teach-vn
cp .env.example .env              # then change the passwords, JWT_SECRET and DEMO_PASSWORD
```

### Option A: backend in Docker, with demo data

```bash
docker compose --profile app up -d --build   # PostgreSQL + backend (demo profile)
curl http://localhost:8080/actuator/health   # {"status":"UP",...}

cd frontend
npm install
npm run dev                                  # http://localhost:5173
```

Sign in with `DEMO_EMAIL` / `DEMO_PASSWORD` from your `.env`. The first build downloads the
Maven dependencies and takes a few minutes.

### Option B: backend from source (for development)

```bash
docker compose up -d              # PostgreSQL :5432, Redis :6379, Mailpit (mail catcher)

cd backend
./mvnw spring-boot:run            # Flyway applies migrations on startup

cd ../frontend
npm install
npm run dev                       # http://localhost:5173
```

Register a new teacher in the UI, or run the backend with demo data:
`SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run`.

The backend reads `../.env` automatically, so no extra environment setup is needed when
running from `backend/`. In dev the Vite server proxies `/api` to the backend port from
`.env` (`SERVER_PORT`), and `/ws` the same way for the live quiz, so the browser only talks to
one origin.

API docs (Swagger UI): http://localhost:8080/swagger-ui.html

Mails sent locally (password reset) are caught by Mailpit: open http://localhost:8025.

`docker compose up -d` also starts RustFS, an S3-compatible store on `localhost:9000`, for essay
files. Set the `STORAGE_*` variables from `.env.example` in your `.env` (compose refuses to
start without the keys). File uploads only work with Option B: inside Docker the backend would
sign URLs for `rustfs:9000`, which the browser cannot reach, so the container keeps uploads
off and essays accept text only.

### Option C: two backend instances behind nginx

```bash
docker compose --profile scale up -d --build      # backend-a + backend-b + nginx on :8080
curl -sI http://localhost:8080/actuator/health    # run it twice: X-Served-By changes
```

nginx ([`deploy/nginx-scale.conf`](deploy/nginx-scale.conf)) sends each request to the next
instance, without sticky sessions, and passes WebSocket upgrades on. Start the frontend as in
Option B and play a live game with a teacher tab and a few student tabs: requests and
WebSockets land on both instances, yet everyone sees the same room (see
[Several instances](#several-instances)). Only `backend-a` seeds the demo data. Use either the
`app` or the `scale` profile, not both: they use the same port.

### Environment variables

| Variable | Used by | Description |
|---|---|---|
| `POSTGRES_PASSWORD` | docker compose | Password of the `smartteach` database user |
| `DB_PORT` | both | Host port of PostgreSQL (default `5432`) |
| `DB_URL` | backend | Full JDBC URL; overrides the local default (cloud deploys) |
| `DB_USERNAME`, `DB_PASSWORD` | backend | Database credentials (locally `smartteach` / same as `POSTGRES_PASSWORD`) |
| `REDIS_URL` | backend | Redis address (default `redis://localhost:6379`); on Render the Key Value's internal URL |
| `REDIS_PORT` | docker compose | Host port of Redis (default `6379`) |
| `SERVER_PORT` | backend, Vite proxy | Backend port (default `8080`; `PORT` is used too, as set by Render) |
| `JWT_SECRET` | backend | HS256 key, **at least 32 bytes** (`openssl rand -base64 48`); the app refuses to start without it |
| `CORS_ALLOWED_ORIGINS` | backend | Comma-separated frontend origins (default `http://localhost:5173`) |
| `AUTH_COOKIE_SECURE` | backend | `true` in production (HTTPS) |
| `AUTH_COOKIE_SAME_SITE` | backend | `Lax` by default; `None` when frontend and backend are on different sites |
| `SPRING_PROFILES_ACTIVE` | backend | `demo` recreates the demo teacher and their data on every start |
| `DEMO_EMAIL`, `DEMO_PASSWORD` | backend (demo profile) | Demo teacher account; the password must have at least 8 characters |
| `KEEP_ALIVE_URL` | backend | Public backend URL for the keep-alive pinger; defaults to `RENDER_EXTERNAL_URL` (set by Render), empty locally |
| `MAIL_HOST`, `MAIL_PORT` | backend | SMTP server for mails (default `localhost:1025`, the Mailpit container) |
| `MAIL_FROM` | backend | Sender address of mails; with Brevo it must be a verified sender |
| `BREVO_API_KEY` | backend | Optional. When set, mails go through Brevo's HTTPS API instead of SMTP (production) |
| `APP_FRONTEND_URL` | backend | Base URL of the link in the reset mail (default `http://localhost:5173`) |
| `METRICS_PASSWORD` | backend | Password of the `prometheus` user for `/actuator/prometheus`; empty keeps the endpoint closed |
| `RATE_LIMIT_ENABLED` | backend | `true` by default; `false` turns the rate limits off (e.g. load tests) |
| `STORAGE_ENDPOINT` | backend | S3 API of the file store: `http://localhost:9000` (RustFS container) or `https://<account-id>.r2.cloudflarestorage.com` |
| `STORAGE_REGION` | backend | `us-east-1` for RustFS, `auto` for R2 |
| `STORAGE_BUCKET` | backend | Bucket for essay files (private); empty turns file uploads off |
| `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` | backend, docker compose | S3 keys; the RustFS container is created with the same pair |
| `STORAGE_CREATE_BUCKET` | backend | `true` locally: create the bucket and its CORS rule on startup. Keep `false` for R2 (set CORS in the dashboard) |
| `AI_PROVIDER` | backend | `claude` calls the Anthropic API, `fake` writes canned drafts (local, CI), empty turns AI drafts off |
| `ANTHROPIC_API_KEY` | backend | API key, only read when `AI_PROVIDER=claude` |
| `AI_MODEL` | backend | Claude model (default `claude-opus-5-5`) |
| `AI_DAILY_QUOTA`, `AI_DEMO_DAILY_QUOTA` | backend | Generations per teacher per day (default 10), and for the shared demo account (default 2) |
| `VITE_API_URL` | frontend build | Backend origin; leave empty when `/api` is proxied (dev server, Vercel) |
| `VITE_WS_URL` | frontend build | Live quiz WebSocket, e.g. `wss://<backend>/ws`; leave empty in dev (Vite proxies `/ws`) |
| `VITE_DEMO_EMAIL`, `VITE_DEMO_PASSWORD` | frontend build | Optional. Shows a "Use demo account" button on the login page. These values end up in the public JS bundle, so use them only for the demo account; locally put them in `frontend/.env.local` |

## Deploy

The repository contains the configuration for a free deployment:

- **Database – Neon** (free PostgreSQL, region Singapore, same as the backend). Create a
  project and use its connection string as
  `DB_URL=jdbc:postgresql://<host>/<db>?sslmode=require`. Flyway creates the schema on the
  first start. Use the direct host, not the `-pooler` one: the app already pools connections
  with Hikari, and migrations are safer on a plain session. The free database suspends after
  5 idle minutes and counts compute time while any connection is open, so `render.yaml` lets
  Hikari close idle connections (`minimumIdle=0`).
- **Redis – Render Key Value** (free, in memory only), created by the same Blueprint in the
  same region. `REDIS_URL` is filled in from its internal connection string, so it is only
  reachable from Render's private network. Nothing in it has to survive a restart.
- **Backend – Render** with [`render.yaml`](render.yaml) (Dashboard → New → Blueprint). It
  builds [`backend/Dockerfile`](backend/Dockerfile): a multi-stage build (JDK 26 + Maven →
  JRE 26), running as a non-root user with the heap sized for a 512 MB container. Render
  asks for the secret values (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS`,
  `DEMO_PASSWORD`, `BREVO_API_KEY`, `MAIL_FROM`, `METRICS_PASSWORD`) and generates
  `JWT_SECRET`. The `prod` profile switches the logs to JSON.
  Render's free plan blocks outgoing SMTP (ports 25, 465, 587), so password reset mails are
  sent through the HTTPS API of [Brevo](https://www.brevo.com) (free plan, verified sender).
  Without `BREVO_API_KEY` the app still runs; reset mails simply fail and are logged. The health check is
  `/actuator/health/liveness`, which does not depend on the database.
- **Frontend – Vercel** with root directory `frontend`.
  [`frontend/vercel.json`](frontend/vercel.json) rewrites `/api/*` to the Render URL and every
  other path to `index.html` (client-side routing). Set `CORS_ALLOWED_ORIGINS` on Render to
  the Vercel URL, and `VITE_WS_URL=wss://<render host>/ws` on Vercel for the live quiz (the
  WebSocket handshake is checked against the same allowed origins). Set `VITE_DEMO_EMAIL` and
  `VITE_DEMO_PASSWORD` on Vercel to the same values as `DEMO_EMAIL` / `DEMO_PASSWORD` on
  Render to show the demo button.

### Keep-alive switch (admin)

Render's free plan stops the backend after 15 minutes without traffic, and the next visitor
waits 2–3 minutes for it to start again. An admin can turn on **Keep server awake** on the
**Quản trị** page (`PUT /api/admin/keep-alive`, `ADMIN` role only). While it is on, the backend
calls its own public URL (`RENDER_EXTERNAL_URL`) every 10 minutes; a request through Render's
public address counts as traffic, so the instance never goes idle.

- The switch is stored in the `system_settings` table, so it survives restarts and redeploys,
  and is cached in memory, so the pinger does not query the database.
- The pinger calls `/actuator/health/liveness`, which does not touch the database: Neon can
  still suspend when nobody is using the app.
- It only keeps a running server awake; it cannot wake one that is already asleep. Open the
  site once after turning it on (or after a redeploy, if it was off).
- Running 24/7 uses about 744 instance hours a month, inside Render's 750 free hours per
  workspace — so keep only one free service awake.

New accounts are always teachers. To make an account an admin, run this in the Neon SQL
editor, then sign out and in again so the new token carries the role:

```sql
UPDATE users SET role = 'ADMIN' WHERE lower(email) = lower('you@example.com');
```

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
| `POST /api/auth/logout` | Revoke the refresh token and clear the cookie (204) |
| `POST /api/auth/forgot-password` | Mail a reset link; always 204, see [Password reset](#password-reset) |
| `POST /api/auth/reset-password` | Set a new password with the token from the link (204; 400 when invalid or expired) |
| `GET /api/me` | Current user (needs `Authorization: Bearer <access token>`) |
| `PUT /api/me/settings` | `{"emailNotifications": false}` turns off assignment mails, see [Background email](#background-email-and-scheduled-jobs) |
| `GET`/`PUT /api/admin/keep-alive` | Keep-alive switch, `ADMIN` only (403 for teachers), see [Deploy](#keep-alive-switch-admin) |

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
  early, see [Question bank search](#question-bank-search-explain-analyze).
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
  [Background email](#background-email-and-scheduled-jobs).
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
([`QuestionStatsService`](backend/src/main/java/com/smartteach/assignment/service/QuestionStatsService.java)),
four queries whatever the class size:

- The groups are one native query in
  [`AttemptAnswerRepository`](backend/src/main/java/com/smartteach/assignment/repository/AttemptAnswerRepository.java).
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
  [`AttemptOrder`](backend/src/main/java/com/smartteach/assignment/service/AttemptOrder.java)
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
instead of typing. Templates are in [docs/templates](docs/templates):

| File | Use |
|---|---|
| [student-list-template.xlsx](docs/templates/student-list-template.xlsx) | Class list with `STT` and `Họ và tên` columns; title rows above the header are fine |
| [student-list-example.csv](docs/templates/student-list-example.csv) | The same list as CSV (UTF-8; comma, semicolon or tab separated) |
| [quiz-template.xlsx](docs/templates/quiz-template.xlsx) | One question per row: kind, prompt, answers A–F, correct letters (`A` or `A,C`), seconds, `x` to ignore accents; a second sheet explains each column |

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
  ([`live_room_save.lua`](backend/src/main/resources/redis/live_room_save.lua)) that checks the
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

## Security & operations

### Rate limits

A token bucket per key, stored in Redis so that all backend instances count together. One Lua
script ([`token_bucket.lua`](backend/src/main/resources/redis/token_bucket.lua)) refills the
bucket for the time that passed and takes a token or returns how long to wait, in one atomic
step, so two instances cannot both take the last token. The key (`ratelimit:{rule}:{key}`)
expires once the bucket would be full again. Each rule allows `capacity` requests per `period`
and refills smoothly; the values are in `app.rate-limit.rules` in `application.yml`. If Redis
cannot be reached, requests are let through and a warning is logged: the limits are there
against abuse, and a Redis outage should not lock teachers out.

| Endpoint | Key | Default |
|---|---|---|
| `login`, `register`, `forgot-password`, `reset-password` | IP | 30 / minute (`auth-ip`, shared) |
| `login` | IP + email | 5 / minute |
| `register` | IP | 5 / hour |
| `refresh` | IP | 60 / minute |
| `forgot-password` | email | 3 / 15 minutes |
| `reset-password` | IP | 10 / 15 minutes |
| `POST /api/public/assignments/{code}/start` | IP | 120 / minute (a class shares one school IP) |
| `POST /api/public/live/{pin}/players` | IP | 120 / minute |
| `POST /api/ai/generations` | teacher | 5 / minute, on top of the daily AI quota |

Over the limit the API answers `429 Too Many Requests` with a `Retry-After` header (seconds)
and a `ProblemDetail`; the frontend shows "try again in N seconds". Behind Render's proxy the
client IP comes from `X-Forwarded-For` (`server.forward-headers-strategy: native`), and the
same behind the nginx of Option C.

### Password reset

1. `POST /api/auth/forgot-password` always answers `204`, whether or not the email has an
   account, and the mail is only queued in the outbox and sent in the background, so the
   response time does not reveal it either.
2. The token is 32 random bytes; only its SHA-256 hash is stored in `password_reset_tokens`
   (Flyway `V5`). It is valid for 30 minutes and works once: using it is a conditional
   `UPDATE … WHERE used_at IS NULL`, so two parallel requests cannot both succeed.
3. The link is `/reset-password#token=…`. A URL fragment is never sent to a server, so the
   token stays out of access logs, and the page removes it from the address bar.
4. After the new password is set, the user's other reset links stop working and **every
   refresh token is revoked**: all sessions are signed out.

Mail goes through an `EmailSender` interface: SMTP locally (Mailpit in `docker-compose.yml`,
inbox at http://localhost:8025) and Brevo's HTTPS API in production, picked by whether
`BREVO_API_KEY` is set. Tests use an in-memory sender. Application code never calls it
directly: mails go through the outbox below.

### Background email and scheduled jobs

Teachers get two mails about an assignment (students have no email address):

- **Reminder**, 24 hours before `dueAt`, only if some students have not submitted: how many have
  not started, how many are in progress, and the assignment code to send them. Assignments open
  for less than 24 hours get none.
- **Summary**, once, when the assignment ends: submitted / not submitted, how many were
  auto-submitted, the average score, and the question with the lowest correct rate with its most
  common wrong answer.

Times are stored in UTC (`TIMESTAMPTZ`, `Instant`) and shown in the mails in Vietnam time
(`Asia/Ho_Chi_Minh`). The mails end with a link to the **Tài khoản** page, where the teacher can
turn them off (`users.email_notifications`, Flyway `V6`); password reset mails are always sent.
Moving the deadline of a published assignment allows a new reminder and summary.

**Outbox pattern.** A mail is never sent inside a request. `MailQueue` inserts a row into
`email_outbox` in the same transaction as the change that caused it, so a summary exists
exactly when the close is committed, and a slow or failing mail provider cannot break or slow a
request. `OutboxSender` sends due rows and marks them `SENT`; a failure is retried after 1, 2, 4
and 8 minutes, and after 5 tries the row is `FAILED` with `last_error` kept. Each row is saved
right after its own send, so a crash re-sends at most one mail (at-least-once). The text of a
mail is cleared once it is sent or given up (a reset mail holds a live link), and finished rows
are deleted after 30 days.

**Claiming work once.** The summary and the reminder are claimed with a conditional update
(`UPDATE assignments SET summary_queued_at = now() WHERE id = ? AND summary_queued_at IS NULL`)
under a row lock, so the job and a teacher's close cannot both send one. These two columns are
not mapped on the JPA entity, so the job never bumps the `version` a teacher's editor holds.

**ShedLock.** Jobs that change the database take a lock in the `shedlock` table
(`JdbcTemplateLockProvider` using the database clock), so with two backend instances each run
happens on one of them only:

| Job | Schedule | Lock |
|---|---|---|
| `AssignmentDeadlineJob` (auto-submit, summary, reminder) | 2 minutes after startup, then every hour | `assignment-deadlines` |
| `OutboxSender` | every 10 s, only when there can be something to send | `email-outbox` |
| `OutboxJob.deleteOld` | 03:30 UTC | `email-outbox-cleanup` |
| `AttemptRetentionJob` | 03:00 UTC | `attempt-retention` |
| `GenerationCleanupJob` (AI jobs older than 7 days) | 03:30 UTC | `ai-generation-cleanup` |
| `LiveService.closeDueQuestions` (live quiz timer) | every 500 ms | none: each due question is claimed with `ZREM` in Redis, see [Several instances](#several-instances) |
| `LiveService.removeExpiredRooms` (PIN index) | every minute | none: removing expired scores twice is harmless |
| Keep-alive ping | every 10 minutes | none: a double ping is harmless, and a lock write would keep the database awake |

Two choices come from the free plans. Render puts the server to sleep, so a cron time can be
missed: the deadline job runs on a fixed delay and its queries look at state ("ended and not
finished yet"), so a late run catches up. Neon suspends the database when no query arrives for
5 minutes, so the outbox is not polled: it is read after a mail is queued (woken after commit),
once after startup, and while rows are still waiting for a retry.

### Optimistic locking

`quizzes` and `assignments` have a `version` column (JPA `@Version`, Flyway `V4`). Responses
include `version`, and `PUT` sends back the version the client loaded. If someone saved in
the meantime (another tab or device), the save is refused with `409 Conflict` instead of
silently overwriting their work; the editor says "Quiz đã được sửa ở nơi khác" and offers a
**Tải lại** button that loads the latest copy. A `PUT` without `version` (scripts) just
overwrites.

### Request id and logs

A filter gives every request an id: the client's `X-Request-Id` if it is a short safe string
(`[A-Za-z0-9._-]{1,64}`), otherwise a new UUID. It is put in the logging MDC, returned in the
`X-Request-Id` response header and added to every `ProblemDetail` as `requestId`, so an error a
user reports can be matched with the server log. Locally logs are plain text with
`[requestId]`; with the `prod` profile they are JSON (one object per line, Elastic Common
Schema) for log tools.

### Metrics

Micrometer with the Prometheus registry at `/actuator/prometheus`. It is not public: a separate
security chain requires HTTP Basic auth as user `prometheus` with `METRICS_PASSWORD` (empty =
endpoint closed), and a teacher's JWT does not open it. Besides the JVM, HTTP and connection
pool metrics, the app publishes:

| Metric | Type | Meaning |
|---|---|---|
| `smartteach_live_rooms_open` | gauge | Live quiz rooms not yet ended |
| `smartteach_attempts_submitted_total` | counter | Assignment attempts submitted |
| `smartteach_attempts_auto_submitted_total` | counter | Attempts submitted by the deadline job or a close |
| `smartteach_ratelimit_rejected_total{rule=…}` | counter | Requests refused with 429, per rule |

```bash
curl -u prometheus:$METRICS_PASSWORD http://localhost:8080/actuator/prometheus | grep smartteach_
```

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

[docs/perf/analytics-seed.sql](docs/perf/analytics-seed.sql) fills an empty database with
100 teachers, 40,000 students, 5,000 assignments, 200,000 attempts and 2,000,000 answers.
[docs/perf/analytics-explain.sql](docs/perf/analytics-explain.sql) runs `EXPLAIN (ANALYZE,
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
[docs/perf/question-bank-seed.sql](docs/perf/question-bank-seed.sql) fills an empty database
with one teacher at the limit (50 quizzes × 50 questions = 2,500) and 2,000 others with 100
questions each, 202,500 questions in all.
[docs/perf/question-bank-explain.sql](docs/perf/question-bank-explain.sql) runs the queries of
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

The simulations and how to run them are in [loadtest/README.md](loadtest/README.md).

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
