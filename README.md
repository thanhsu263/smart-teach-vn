# SmartTeach

[![CI](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/ci.yml/badge.svg)](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/ci.yml)
[![Coverage](https://raw.githubusercontent.com/thanhsu263/smart-teach-vn/badges/jacoco.svg)](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/ci.yml)
[![CodeQL](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/codeql.yml/badge.svg)](https://github.com/thanhsu263/smart-teach-vn/actions/workflows/codeql.yml)

SmartTeach helps Vietnamese high-school teachers manage classes, build quizzes and give them
to a class as assignments. Students need no account: each gets a personal access code, opens
the shared link, answers (autosaved) and is graded on the server. The teacher sees the average
score, who has not started and an item analysis of every question. In class, a quiz can also
run as a **live game**: students join with a 6-digit PIN and rankings update in real time.

It is a portfolio project for a Java backend internship: a Spring Boot REST API with JWT auth,
PostgreSQL + Flyway, integration tests on a real database (Testcontainers) and a React
frontend. The UI is in Vietnamese; code, API and docs are in English.

**Live demo:** https://smart-teach-vn.vercel.app · **API docs:** https://smartteach-api.onrender.com/swagger-ui.html

Press **Dùng tài khoản demo** on the login page to look around without registering. The demo
data is recreated on every backend start, so feel free to change anything.

> The demo runs on free plans: after 15 idle minutes the first request can take 2–3 minutes
> while the backend and database wake up.

## Screenshots

<table>
  <tr><th>Landing page</th><th>Dashboard</th></tr>
  <tr><td><img src="docs/screenshots/landing.png" alt="Landing page" width="390"></td><td><img src="docs/screenshots/dashboard.png" alt="Teacher dashboard" width="390"></td></tr>
  <tr><th>Assignment analytics</th><th>Quiz editor</th></tr>
  <tr><td><img src="docs/screenshots/assignment-analytics.png" alt="Assignment analytics" width="390"></td><td><img src="docs/screenshots/quiz-editor.png" alt="Quiz editor" width="390"></td></tr>
  <tr><th>Class and student codes</th><th>Live quiz: answers revealed</th></tr>
  <tr><td><img src="docs/screenshots/class-detail.png" alt="Class and student codes" width="390"></td><td><img src="docs/screenshots/live-host-reveal.png" alt="Live quiz: answers revealed" width="390"></td></tr>
</table>

<table>
  <tr><th>Student answering</th><th>Student result</th><th>Live quiz (student)</th></tr>
  <tr><td><img src="docs/screenshots/student-attempt.png" alt="Student answering" width="250"></td><td><img src="docs/screenshots/student-result.png" alt="Student result" width="250"></td><td><img src="docs/screenshots/live-player-question.png" alt="Live quiz: student answering" width="250"></td></tr>
</table>

**Lighthouse** (production build, median of 3 runs):

| Page | Performance, phone | Performance, desktop | Accessibility |
|---|---|---|---|
| Landing | 100 | 99 | 100 |
| Login | 95 | 100 | 100 |
| Classes | 94 | 100 | 100 |
| Student assignment | 96 | 100 | 100 |

The UI redesign added 5.9 KB of gzipped JavaScript to the teacher app; the 3D landing scene
loads only on wide screens. Before/after numbers are in [docs/features.md](docs/features.md#ui).

## Features

- **Auth:** 15-minute JWT access token, rotating refresh token in an `HttpOnly` cookie with
  reuse detection, roles `TEACHER` / `ADMIN`, password reset by email, sign in with Google.
- **Classes and students:** add many students at once; each gets a one-time-shown access code.
- **Quizzes:** five question kinds (single, multiple, true/false, accent-insensitive short
  text, essay), validated per kind, and a [question bank](docs/features.md#question-bank).
- **[AI question drafts](docs/features.md#ai-question-drafts):** Claude drafts questions from a
  lesson or PDF in a background job (progress over SSE); the teacher reviews them.
- **Assignments:** a quiz snapshot on publish, autosave, server-side grading,
  [essays and file uploads](docs/features.md#essays-and-file-uploads) and
  [basic anti-cheat](docs/features.md#anti-cheat).
- **[Item analysis](docs/features.md#item-analysis):** difficulty, discrimination index and the
  most chosen wrong answer of every question.
- **[Live quiz](docs/features.md#live-quiz):** PIN join, points for correctness and speed,
  WebSocket (STOMP); rooms live in Redis, so the backend can run as
  [several instances](docs/features.md#several-instances).
- **[Classroom tools](docs/features.md#classroom-tools):** a public `/tools` page (name picker,
  groups, timer, noise meter, seating plan, QR codes) that needs no account.
- **[Pro plans](docs/features.md#pro-plans):** monthly or yearly through a fake checkout, or
  granted by an admin; Pro saves tool lists and fills them from a class.
- **[Chatbots (RAG)](docs/features.md#chatbots-rag):** a help bot over the app's guide and, for
  Pro, Q&A over the teacher's documents (pgvector, answers by Claude with cited sources).
- **Background jobs:** deadline grading, emails through a transactional outbox, deletion of
  student data after 90 days.
- **[Excel import / export](docs/features.md#excel-import-and-export)** of students, questions
  and results.
- **[Security & operations](docs/operations.md#security--operations):** rate limits, optimistic
  locking, request ids, JSON logs and Prometheus metrics.

## Tech stack

- **Backend:** Java 26, Spring Boot 4.1 (Web MVC, Security, OAuth2 Resource Server, Data JPA,
  Validation, Actuator, WebSocket + STOMP), Flyway, MapStruct, Lombok, springdoc-openapi
- **Data:** PostgreSQL 18 with pgvector (Neon); Redis 8 for live rooms, rate limits and pub/sub
- **Tests:** JUnit 5, Mockito, Testcontainers, JaCoCo, ArchUnit, Gatling
- **Frontend:** React + Vite + TypeScript, React Router, TanStack Query, Tailwind CSS,
  react-hook-form + zod, axios, @stomp/stompjs
- **CI / deploy:** GitHub Actions (Checkstyle, CodeQL, Dependabot), Docker, Render, Vercel

## Architecture

```mermaid
flowchart LR
    B[Browser] -->|pages, /api/*| V[Vercel<br/>React build]
    V -->|rewrite /api/*| R[Render<br/>Spring Boot in Docker]
    B -.->|WebSocket /ws<br/>live quiz only| R
    R -->|JDBC + Flyway| S[(Neon<br/>PostgreSQL)]
    R -->|live rooms, rate limits,<br/>pub/sub| K[(Render Key Value<br/>Redis)]
```

Vercel forwards `/api/*` to the backend, so the refresh cookie is first-party and works with
`SameSite=Lax`. Rewrites cannot carry WebSockets, so the live quiz connects to `/ws` directly
(`VITE_WS_URL`). The backend is split by feature (`auth`, `user`, `classroom`, `quiz`,
`assignment`, `live`, `common`), each with `controller / service / repository / entity / dto /
mapper`; the schema is in [docs/erd.md](docs/erd.md).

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
cd frontend && npm install && npm run dev    # http://localhost:5173
```

Sign in with `DEMO_EMAIL` / `DEMO_PASSWORD` from your `.env`.

**Option B – backend from source:**

```bash
docker compose up -d                          # PostgreSQL, Redis, Mailpit, RustFS
cd backend && ./mvnw spring-boot:run          # Flyway applies migrations on startup
cd frontend && npm install && npm run dev     # in a second terminal
```

The backend reads `../.env` itself; add `SPRING_PROFILES_ACTIVE=demo` for demo data. Swagger UI
is at http://localhost:8080/swagger-ui.html, mails land in Mailpit at http://localhost:8025.

**Option C – two instances behind [nginx](deploy/nginx-scale.conf):** `docker compose --profile scale up -d --build`.
Environment variables: [`.env.example`](.env.example), [docs/operations.md](docs/operations.md#environment-variables).

## Deploy

| Part | Host | Notes |
|---|---|---|
| Frontend | Vercel (root `frontend`) | [`vercel.json`](frontend/vercel.json) rewrites `/api/*` to the backend |
| Backend | Render, Docker | [`render.yaml`](render.yaml) Blueprint, multi-stage [`Dockerfile`](backend/Dockerfile) (JRE 26, non-root) |
| Database | Neon PostgreSQL, Singapore | Flyway creates the schema on the first start |
| Redis | Render Key Value (free) | Created by the same Blueprint |
| Email | Brevo HTTPS API | Render's free plan blocks outgoing SMTP |

Step-by-step notes are in [docs/operations.md](docs/operations.md#deploy).

## Tests

```bash
cd backend && ./mvnw verify       # needs Docker running (Testcontainers)
cd frontend && npm run lint && npm run build
```

- Integration tests run against real PostgreSQL, Redis and S3 in containers: the full
  assignment flow, "another teacher gets 404" on every endpoint, refresh-token reuse, rate
  limits, a live game over a real STOMP client and two instances sharing one Redis.
- `mvn verify` fails if JaCoCo line coverage of any `service` package drops below 70%.
- ArchUnit checks module boundaries; Checkstyle, CodeQL and Dependabot run in CI.

List and analytics endpoints run a fixed number of SQL statements (no N+1), analytics queries
take under 0.3 ms on 200,000 attempts, and 200 students submitting at once get p95 313 ms with
no errors. Details in [docs/testing.md](docs/testing.md).

## More documentation

- [docs/features.md](docs/features.md) – how each feature works and why
- [docs/operations.md](docs/operations.md) – environment variables, deploy, jobs, logs, metrics
- [docs/testing.md](docs/testing.md) – test coverage, performance and load tests
- [docs/erd.md](docs/erd.md) – database schema
- [loadtest/README.md](loadtest/README.md) – Gatling simulations

## Credits

- Landing layout inspired by [Hopewell](https://preview.themewagon.com/hopewell/)
  ([ThemeWagon](https://themewagon.com/)), dashboard shell by Modernize
  ([AdminMart](https://adminmart.com/)). Only layout ideas were used; no code, images, logos or
  text were copied.
- `frontend/public/hero/models/eraser.glb`: "Eraser" by Poly by Google,
  [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/), used unchanged
  ([ATTRIBUTION.md](frontend/public/hero/models/ATTRIBUTION.md)). The 3D classroom model is not
  in the repository while its licence is checked; the hero falls back to a CSS background.
