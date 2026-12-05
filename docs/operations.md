# Deploy and operations

Configuration, deployment, security and background jobs. Back to the [README](../README.md).

## Environment variables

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
| `GOOGLE_CLIENT_ID` | backend | OAuth client ID for *Sign in with Google* (not a secret, it is sent to the browser); empty hides the button. See [Google sign-in](#google-sign-in) |
| `BILLING_FAKE_GATEWAY` | backend | `true` turns on the fake checkout for Pro plans (default `true`, `false` in the `prod` profile); set it on the demo deploy to try buying |
| `TOOLS_EMBED_HOSTS` | backend | Comma-separated hosts an admin may embed on `/tools` in an iframe (default: YouTube, Google Docs, GeoGebra, PhET, Wordwall, Quizlet) |
| `STORAGE_ENDPOINT` | backend | S3 API of the file store: `http://localhost:9000` (RustFS container) or `https://<account-id>.r2.cloudflarestorage.com` |
| `STORAGE_REGION` | backend | `us-east-1` for RustFS, `auto` for R2 |
| `STORAGE_BUCKET` | backend | Bucket for essay files (private); empty turns file uploads off |
| `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` | backend, docker compose | S3 keys; the RustFS container is created with the same pair |
| `STORAGE_CREATE_BUCKET` | backend | `true` locally: create the bucket and its CORS rule on startup. Keep `false` for R2 (set CORS in the dashboard) |
| `AI_PROVIDER` | backend | `claude` calls the Anthropic API, `fake` writes canned drafts (local, CI), empty turns AI drafts off |
| `ANTHROPIC_API_KEY` | backend | API key, only read when `AI_PROVIDER=claude` |
| `AI_MODEL` | backend | Claude model (default `claude-opus-5-5`) |
| `AI_DAILY_QUOTA`, `AI_DEMO_DAILY_QUOTA` | backend | Generations per teacher per day (default 10), and for the shared demo account (default 2) |
| `RAG_EMBEDDINGS` | backend | Chatbots: `voyage` (real embeddings), `fake` (word hashes, tests and local UI work) or empty (chatbots off). Answers also need `AI_PROVIDER` |
| `VOYAGE_API_KEY` | backend | Voyage AI key (dashboard.voyageai.com), only read when `RAG_EMBEDDINGS=voyage` |
| `RAG_EMBEDDING_MODEL` | backend | Voyage model with 1024-number vectors (default `voyage-4`); changing it re-embeds the help guide on the next start, uploaded documents must be added again |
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
- **Backend – Render** with [`render.yaml`](../render.yaml) (Dashboard → New → Blueprint). It
  builds [`backend/Dockerfile`](../backend/Dockerfile): a multi-stage build (JDK 26 + Maven →
  JRE 26), running as a non-root user with the heap sized for a 512 MB container. Render
  asks for the secret values (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS`,
  `DEMO_PASSWORD`, `BREVO_API_KEY`, `MAIL_FROM`, `METRICS_PASSWORD`) and generates
  `JWT_SECRET`. The `prod` profile switches the logs to JSON.
  Render's free plan blocks outgoing SMTP (ports 25, 465, 587), so password reset mails are
  sent through the HTTPS API of [Brevo](https://www.brevo.com) (free plan, verified sender).
  Without `BREVO_API_KEY` the app still runs; reset mails simply fail and are logged. The health check is
  `/actuator/health/liveness`, which does not depend on the database.
- **Frontend – Vercel** with root directory `frontend`.
  [`frontend/vercel.json`](../frontend/vercel.json) rewrites `/api/*` to the Render URL and every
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

### Google sign-in

The Google button appears only when the backend has `GOOGLE_CLIENT_ID`. To create one:

1. [Google Cloud Console](https://console.cloud.google.com) → **APIs & Services → OAuth consent
   screen**: app name, support email, audience *External*. The basic scopes (email, profile)
   need no Google review.
2. **Credentials → Create credentials → OAuth client ID**, type *Web application*. Under
   **Authorized JavaScript origins** add every frontend address, e.g. `http://localhost:5173`
   and the Vercel URL. No redirect URI is needed: the button hands the ID token straight to
   the page.
3. Put the client ID (`….apps.googleusercontent.com`) into `GOOGLE_CLIENT_ID` in `.env` and on
   Render. It is not a secret; there is no client secret to store.

### Chatbots

The [chatbots](features.md#chatbots-rag) need three things:

1. **pgvector in the database.** Migration `V14` runs `CREATE EXTENSION IF NOT EXISTS vector`.
   Neon has the extension, and docker compose uses the `pgvector/pgvector:pg18` image.
2. **An embeddings key.** Create one at [Voyage AI](https://dashboard.voyageai.com), which has
   free tokens. Then set `RAG_EMBEDDINGS=voyage` and `VOYAGE_API_KEY` in `.env` and on Render.
3. **An answer provider.** Set `AI_PROVIDER=claude` and `ANTHROPIC_API_KEY`, the same as for
   AI drafts.

The first start with a key embeds the help guide, which takes a few seconds. Later starts skip
pages that did not change.

**Moving an existing local database to the pgvector image.** Older checkouts ran
`postgres:18-alpine`. The data volume can be kept, because the major version is the same.
Recreate only the `db` container:

```bash
docker compose up -d db          # pulls pgvector/pgvector:pg18 and recreates the container
docker compose exec db psql -U smartteach -d smartteach \
  -c "REINDEX DATABASE smartteach;" \
  -c "ALTER DATABASE smartteach REFRESH COLLATION VERSION;"
```

You need the second command because the Alpine image sorts text with musl and the pgvector
image sorts it with glibc. Indexes on text, such as the unique `lower(email)`, must be rebuilt
under the new sort order.

## Security & operations

### Rate limits

A token bucket per key, stored in Redis so that all backend instances count together. One Lua
script ([`token_bucket.lua`](../backend/src/main/resources/redis/token_bucket.lua)) refills the
bucket for the time that passed and takes a token or returns how long to wait, in one atomic
step, so two instances cannot both take the last token. The key (`ratelimit:{rule}:{key}`)
expires once the bucket would be full again. Each rule allows `capacity` requests per `period`
and refills smoothly; the values are in `app.rate-limit.rules` in `application.yml`. If Redis
cannot be reached, requests are let through and a warning is logged: the limits are there
against abuse, and a Redis outage should not lock teachers out.

| Endpoint | Key | Default |
|---|---|---|
| `login`, `register`, `google`, `forgot-password`, `reset-password` | IP | 30 / minute (`auth-ip`, shared) |
| `login` | IP + email | 5 / minute |
| `register` | IP | 5 / hour |
| `refresh` | IP | 60 / minute |
| `forgot-password` | email | 3 / 15 minutes |
| `reset-password` | IP | 10 / 15 minutes |
| `POST /api/public/assignments/{code}/start` | IP | 120 / minute (a class shares one school IP) |
| `POST /api/public/live/{pin}/players` | IP | 120 / minute |
| `POST /api/ai/generations` | teacher | 5 / minute, on top of the daily AI quota |
| `POST /api/public/help/chat` | IP | 20 / minute |
| `POST /api/documents/chat` | teacher | 10 / minute |
| `POST /api/documents` | teacher | 20 / hour |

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
| `LiveService.closeDueQuestions` (live quiz timer) | every 500 ms | none: each due question is claimed with `ZREM` in Redis, see [Several instances](features.md#several-instances) |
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
