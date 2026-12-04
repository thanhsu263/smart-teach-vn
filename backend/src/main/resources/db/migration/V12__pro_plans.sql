-- Pro plans (Phase 22). A user has Pro while pro_until is in the future; admins always have it.
-- Buying again extends from the later of now and pro_until, so paid days are never lost.
ALTER TABLE users ADD COLUMN pro_until TIMESTAMPTZ;

-- One row per purchase or admin grant. Payment goes through a fake gateway for now; a real one
-- would confirm orders from its webhook through the same code path.
CREATE TABLE pro_orders (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code       VARCHAR(12) NOT NULL
        CONSTRAINT uq_pro_orders_code UNIQUE
        CONSTRAINT ck_pro_orders_code CHECK (code ~ '^[0-9A-F]{12}$'),
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- NULL for admin grants, which give any number of days.
    plan       VARCHAR(10) CONSTRAINT ck_pro_orders_plan CHECK (plan IN ('pro_month', 'pro_year')),
    days       INTEGER     NOT NULL CONSTRAINT ck_pro_orders_days CHECK (days BETWEEN 1 AND 3650),
    amount_vnd INTEGER     NOT NULL CONSTRAINT ck_pro_orders_amount CHECK (amount_vnd >= 0),
    provider   VARCHAR(10) NOT NULL CONSTRAINT ck_pro_orders_provider CHECK (provider IN ('fake', 'admin')),
    status     VARCHAR(10) NOT NULL
        CONSTRAINT ck_pro_orders_status CHECK (status IN ('pending', 'paid', 'cancelled')),
    created_at TIMESTAMPTZ NOT NULL,
    paid_at    TIMESTAMPTZ,
    CONSTRAINT ck_pro_orders_paid_at CHECK ((status = 'paid') = (paid_at IS NOT NULL))
);

-- "My orders", newest first.
CREATE INDEX ix_pro_orders_user ON pro_orders (user_id, id DESC);

-- A Pro user's saved lists and settings for one tool, as the tool's own JSON.
CREATE TABLE tool_data (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    tool_slug  VARCHAR(40) NOT NULL REFERENCES tools (slug) ON DELETE CASCADE,
    data       JSONB       NOT NULL,
    version    BIGINT      NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_tool_data_user_tool UNIQUE (user_id, tool_slug)
);

-- Deleting a tool cascades here; the unique constraint already covers lookups by user.
CREATE INDEX ix_tool_data_tool ON tool_data (tool_slug);
