# Database (ERD)

PostgreSQL 18, created by Flyway (`backend/src/main/resources/db/migration`). Text columns are
`VARCHAR` (UTF-8), times are `TIMESTAMPTZ` and the quiz snapshot is `JSONB`. Audit columns (`created_at`, `updated_at`) are left out
of the diagram.

```mermaid
erDiagram
    users ||--o{ refresh_tokens : "has"
    users ||--o{ classes : "owns"
    users ||--o{ quizzes : "owns"
    users ||--o{ assignments : "owns"
    users ||--o{ pro_orders : "buys"
    users ||--o{ tool_data : "saves"
    users |o--o{ kb_documents : "uploads"
    kb_documents ||--o{ kb_chunks : "is split into"
    classes ||--o{ students : "has"
    classes ||--o{ assignments : "receives"
    quizzes ||--o{ questions : "has"
    quizzes |o--o{ assignments : "is given as"
    questions ||--o{ options : "has"
    questions ||--o{ question_accepted_answers : "accepts"
    assignments ||--o{ attempts : "has"
    students ||--o{ attempts : "makes"
    attempts ||--o{ attempt_answers : "saves"
    attempts |o--o{ attempt_files : "uploads"

    users {
        bigint id PK
        varchar email UK
        varchar password_hash "BCrypt, null for Google-only accounts"
        varchar google_sub UK "Google account id"
        varchar full_name
        varchar role "TEACHER | ADMIN"
        timestamptz pro_until "Pro while in the future"
    }
    pro_orders {
        bigint id PK
        varchar code UK "12 hex"
        bigint user_id FK
        varchar plan "pro_month | pro_year | NULL"
        int days
        int amount_vnd
        varchar provider "fake | admin"
        varchar status "pending | paid | cancelled"
        timestamptz paid_at
    }
    tool_data {
        bigint id PK
        bigint user_id FK
        varchar tool_slug FK "tools.slug"
        jsonb data
        bigint version
    }
    kb_documents {
        bigint id PK
        bigint owner_id FK "NULL for a help guide page"
        varchar title
        varchar content_hash "SHA-256 of the text"
        varchar embedding_model "e.g. voyage-4"
    }
    kb_chunks {
        bigint id PK
        bigint document_id FK
        int position
        varchar content "about 1000 characters"
        vector embedding "vector(1024), pgvector"
    }
    refresh_tokens {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK "SHA-256"
        uuid family_id "rotation chain"
        timestamptz expires_at
        timestamptz revoked_at
    }
    classes {
        bigint id PK
        bigint owner_id FK
        varchar name
    }
    students {
        bigint id PK
        bigint class_id FK
        varchar name
        int position
        varchar access_code_hash "SHA-256, indexed"
        varchar code_hint "last 4 chars"
    }
    quizzes {
        bigint id PK
        bigint owner_id FK
        varchar title
    }
    questions {
        bigint id PK
        bigint quiz_id FK
        int position
        varchar kind "single | true_false | multi | short_text"
        varchar prompt
        int time_limit_s
        boolean ignore_diacritics
    }
    options {
        bigint id PK
        bigint question_id FK
        int position
        varchar label
        boolean is_correct
    }
    question_accepted_answers {
        bigint id PK
        bigint question_id FK
        varchar value
    }
    assignments {
        bigint id PK
        bigint owner_id FK
        bigint class_id FK
        bigint quiz_id FK "NULL after the quiz is deleted"
        varchar title
        jsonb quiz_snapshot "frozen on publish"
        varchar public_code UK "10 hex chars"
        timestamptz opens_at
        timestamptz due_at
        varchar reveal_policy "immediate | after_close"
        varchar status "draft | published | closed"
        timestamptz closed_at
    }
    attempts {
        bigint id PK
        bigint assignment_id FK
        bigint student_id FK
        varchar status "in_progress | pending_review | submitted | invalidated"
        varchar token_hash UK "SHA-256 of the attempt token"
        timestamptz started_at
        timestamptz submitted_at
        int score
        int correct_count
        int question_total
    }
    attempt_answers {
        bigint id PK
        bigint attempt_id FK
        int position
        varchar answer "JSON"
        boolean is_correct "set on submit, or by the teacher for essays"
        varchar feedback "essay feedback"
    }
    attempt_files {
        bigint id PK
        bigint attempt_id FK "NULL once the attempt is deleted"
        int position
        varchar object_key UK "attempts/{attemptId}/{uuid}"
        varchar file_name
        varchar content_type
        bigint size_bytes "1 B to 10 MB"
        boolean uploaded "true after the bytes were checked"
    }
```

Rules enforced by the database:

- `users`: unique index on `lower(email)`, so two emails that differ only in case cannot both
  be registered (the service also lower-cases emails before saving them). `google_sub` is
  unique, and `CHECK (password_hash IS NOT NULL OR google_sub IS NOT NULL)` keeps every account
  able to sign in.
- `attempts`: partial unique index on `(assignment_id, student_id) WHERE status = 'in_progress'`,
  so one student cannot have two attempts in progress for the same assignment, even when two
  "start" requests arrive at the same time.
- CHECK constraints for every enum column, text lengths, `due_at > opens_at`, the `public_code`
  format (`^[0-9A-F]{10}$`), a snapshot once published and
  "`closed_at` is set only when the status is `closed`" (same idea for `submitted_at`).
- Deletes cascade: deleting a class removes its students, assignments and their attempts;
  deleting a student removes that student's attempts; deleting a quiz keeps the assignments made
  from it (`quiz_id` becomes `NULL`, the snapshot stays). Deleting an attempt sets
  `attempt_files.attempt_id` to `NULL` instead: the file itself lives in object storage, so the
  nightly retention job deletes the object first and then the row.
- PostgreSQL does not index foreign keys by itself, so every foreign key used in a lookup or a
  cascade has its own index.

Tables outside the diagram (no foreign keys): `tools`, the [classroom tools](features.md#classroom-tools)
registry, checks the slug format (`^[a-z0-9]+(-[a-z0-9]+)*$`), the kind and access values and
"built-in tools have no URL, the others an `https://` one". `system_settings` is a single row of
app-wide switches. `tool_data` has a unique `(user_id, tool_slug)` and cascades from both;
`pro_orders` checks that `paid_at` is set exactly when the status is `paid`.

`kb_documents` and `kb_chunks` hold the [chatbots'](features.md#chatbots-rag) knowledge. Help
guide pages have no owner and a unique title (partial index `WHERE owner_id IS NULL`); a
teacher's documents cascade from `users`, and chunks from their document. The `vector` type
comes from the pgvector extension, which `V14` creates. There is no vector index on purpose:
every search is limited to one teacher's documents or to the guide, a few thousand rows at most,
where an exact scan is fast and never misses a row.
