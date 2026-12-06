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

Landing page and the teacher dashboard on a laptop (1280×800):

<table>
  <tr><th>Landing page</th><th>Dashboard</th></tr>
  <tr><td><img src="docs/screenshots/landing.png" alt="Landing page" width="390"></td><td><img src="docs/screenshots/dashboard.png" alt="Teacher dashboard" width="390"></td></tr>
</table>

Teacher pages (1280×800):

<table>
  <tr><th>Assignment analytics</th><th>Quiz editor</th></tr>
  <tr><td><img src="docs/screenshots/assignment-analytics.png" alt="Assignment analytics" width="390"></td><td><img src="docs/screenshots/quiz-editor.png" alt="Quiz editor" width="390"></td></tr>
  <tr><th>Class and student codes</th><th>Assignments</th></tr>
  <tr><td><img src="docs/screenshots/class-detail.png" alt="Class and student codes" width="390"></td><td><img src="docs/screenshots/assignments.png" alt="Assignments" width="390"></td></tr>
  <tr><th>Live quiz: lobby (teacher)</th><th>Live quiz: answers revealed (teacher)</th></tr>
  <tr><td><img src="docs/screenshots/live-host-lobby.png" alt="Live quiz: lobby (teacher)" width="390"></td><td><img src="docs/screenshots/live-host-reveal.png" alt="Live quiz: answers revealed (teacher)" width="390"></td></tr>
</table>

Phone layout (375×812):

<table>
  <tr><th>Landing page</th><th>Login with the demo button</th><th>Navigation drawer</th></tr>
  <tr><td><img src="docs/screenshots/landing-mobile.png" alt="Landing page on a phone" width="250"></td><td><img src="docs/screenshots/login-mobile.png" alt="Login with the demo button" width="250"></td><td><img src="docs/screenshots/mobile-menu.png" alt="Navigation drawer" width="250"></td></tr>
  <tr><th>Student answering</th><th>Student result</th><th>Live quiz: student answering</th></tr>
  <tr><td><img src="docs/screenshots/student-attempt.png" alt="Student answering" width="250"></td><td><img src="docs/screenshots/student-result.png" alt="Student result" width="250"></td><td><img src="docs/screenshots/live-player-question.png" alt="Live quiz: student answering" width="250"></td></tr>
  <tr><th>Live quiz: student after the reveal</th><th></th><th></th></tr>
  <tr><td><img src="docs/screenshots/live-player-reveal.png" alt="Live quiz: student after the reveal" width="250"></td><td></td><td></td></tr>
</table>

### Lighthouse

Production build, median of 3 runs, before → after the UI redesign (app shell, dashboard and
landing page). "JS" is the gzip size of the scripts the page downloads.

| Page | Performance 375 px | Performance 1280 px | Accessibility | JS (gzip) |
|---|---|---|---|---|
| Landing `/` (new) | 100 | 99 | 100 | 3D scene loads only on wide screens, after the page |
| Login | 94 → 95 | 100 → 100 | 100 → 100 | 184.9 → 185.8 KB |
| Classes | 97 → 94 | 100 → 100 | 100 → 100 | 187.4 → 188.5 KB |
| Student assignment | 96 → 96 | 100 → 100 | 100 → 100 | 184.9 → 185.8 KB |

All teacher-app JavaScript together grew from 273.9 to 279.8 KB gzip; CSS from 8.2 to 10.7 KB.
More in [docs/features.md](docs/features.md#ui).

## Features

- **Auth:** 15-minute JWT access token, rotating refresh token in an `HttpOnly` cookie with
  reuse detection, roles `TEACHER` / `ADMIN`, password reset by email, sign in with Google
  (ID token checked against Google's keys, account linked by verified email).
- **Classes and students:** add many students at once; each gets a one-time-shown access code.
- **Quizzes:** five question kinds (single, multiple, true/false, short text with
  accent-insensitive matching, essay), validated per kind, and a searchable
  [question bank](docs/features.md#question-bank).
- **[AI question drafts](docs/features.md#ai-question-drafts):** Claude writes draft questions
  from a lesson or a PDF in a background job (progress over SSE); the teacher reviews them.
- **Assignments:** publishing freezes a snapshot of the quiz, answers autosave, grading happens on
  the server, [essays and file uploads](docs/features.md#essays-and-file-uploads) go to private
  object storage, and [basic anti-cheat](docs/features.md#anti-cheat) shuffles questions per student.
- **[Item analysis](docs/features.md#item-analysis):** difficulty, discrimination index and the
  most chosen wrong answer of every question.
- **[Live quiz](docs/features.md#live-quiz):** students join with a PIN, points depend on
  correctness and speed, state is pushed over WebSocket (STOMP). Rooms live in Redis, so the
  backend can run as [several instances](docs/features.md#several-instances).
- **[Classroom tools](docs/features.md#classroom-tools):** a public `/tools` page (name picker
  wheel, groups, timer, noise meter, seating plan, dice and draws, QR codes) that runs in the
  browser without an account; admins order and lock the tools and add links or embeds.
- **[Pro plans](docs/features.md#pro-plans):** 1 month (50,000đ) or 1 year (500,000đ) through a
  fake checkout for the demo, or granted by an admin; Pro saves tool lists to the account and
  fills them from a class.
- **[Chatbots (RAG)](docs/features.md#chatbots-rag):** a public help bot over the app's guide
  and, for Pro, questions over the teacher's own documents. Voyage embeddings in PostgreSQL
  (pgvector), answers by Claude with cited sources.
- **Background jobs:** deadline grading, reminder and summary emails through a transactional
  outbox, and deletion of student data after 90 days.
- **[Excel import / export](docs/features.md#excel-import-and-export)** of student lists, quiz
  questions and results.
- **[Security & operations](docs/operations.md#security--operations):** rate limits, optimistic
  locking, request ids, JSON logs and Prometheus metrics.

## Tech stack

- **Backend:** Java 26, Spring Boot 4.1 (Web MVC, Security, OAuth2 Resource Server for JWT,
  Data JPA, Validation, Actuator, WebSocket + STOMP), Flyway, MapStruct, Lombok, springdoc-openapi
- **Database:** PostgreSQL 18 with pgvector (Neon in production); Redis 8 for live quiz rooms, rate limits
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

**Option A – backend in Docker, with demo data:**

```bash
docker compose --profile app up -d --build   # PostgreSQL + Redis + backend (demo profile)
curl http://localhost:8080/actuator/health   # {"status":"UP",...}
cd frontend && npm install && npm run dev    # http://localhost:5173
```

Sign in with `DEMO_EMAIL` / `DEMO_PASSWORD` from your `.env`.

**Option B – backend from source (for development):**

```bash
docker compose up -d                          # PostgreSQL, Redis, Mailpit, RustFS
cd backend && ./mvnw spring-boot:run          # Flyway applies migrations on startup
cd frontend && npm install && npm run dev     # in a second terminal
```

The backend reads `../.env` by itself. Swagger UI is at http://localhost:8080/swagger-ui.html,
and mails (password reset) land in Mailpit at http://localhost:8025. Add
`SPRING_PROFILES_ACTIVE=demo` to get the demo data.

**Option C – two backend instances behind nginx:** `docker compose --profile scale up -d --build`
starts two backends and a round-robin [nginx](deploy/nginx-scale.conf) on `:8080`; a live game
then works across both instances.

Every environment variable is described in [`.env.example`](.env.example) and in
[docs/operations.md](docs/operations.md#environment-variables).

## Deploy

| Part | Host | Notes |
|---|---|---|
| Frontend | Vercel (root `frontend`) | [`vercel.json`](frontend/vercel.json) rewrites `/api/*` to the backend |
| Backend | Render, Docker | [`render.yaml`](render.yaml) Blueprint, multi-stage [`Dockerfile`](backend/Dockerfile) (JRE 26, non-root) |
| Database | Neon PostgreSQL, Singapore | Flyway creates the schema on the first start |
| Redis | Render Key Value (free) | Created by the same Blueprint; `REDIS_URL` comes from its internal URL |
| Email | Brevo HTTPS API | Render's free plan blocks outgoing SMTP |

Step-by-step notes, the keep-alive switch and how to make an account admin are in
[docs/operations.md](docs/operations.md#deploy).

## Tests

```bash
cd backend && ./mvnw verify       # needs Docker running (Testcontainers)
cd frontend && npm run lint && npm run build
```

- Integration tests run against real PostgreSQL, Redis and an S3 store in containers: the full
  assignment flow, "another teacher gets 404" on every endpoint, refresh-token reuse, rate limits,
  a live game over a real STOMP client, and two app instances sharing one Redis.
- `mvn verify` fails if line coverage (JaCoCo) of any `service` package drops below 70%.
- ArchUnit checks the module boundaries, Checkstyle runs on every build, and CodeQL and
  Dependabot run on GitHub.

Measured results: every list and analytics endpoint runs a fixed number of SQL statements (no
N+1), the analytics queries take under 0.3 ms on 200,000 attempts, and 200 students submitting
at the same moment get p95 313 ms with no errors. Details in
[docs/testing.md](docs/testing.md).

## More documentation

- [docs/features.md](docs/features.md) – how each feature works and why (auth, assignments, AI,
  live quiz, several instances, UI)
- [docs/operations.md](docs/operations.md) – environment variables, deploy, rate limits, jobs,
  logs and metrics
- [docs/testing.md](docs/testing.md) – what the tests cover, performance and load tests
- [docs/erd.md](docs/erd.md) – database schema
- [loadtest/README.md](loadtest/README.md) – Gatling simulations

## Credits

- The landing page layout is inspired by the
  [Hopewell](https://preview.themewagon.com/hopewell/) template from [ThemeWagon](https://themewagon.com/), and the teacher dashboard shell
  by the Modernize (MUI) template from [AdminMart](https://adminmart.com/). Only the layout ideas were used: no
  code, images, logos or text were copied, and no Bootstrap or MUI is installed.
- `frontend/public/hero/models/eraser.glb`: "Eraser" by Poly by Google, licensed under
  [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/), used unchanged (see
  [ATTRIBUTION.md](frontend/public/hero/models/ATTRIBUTION.md)). The 3D classroom model is not
  in the repository while its licence is being checked; without it the hero shows a CSS
  background instead.
