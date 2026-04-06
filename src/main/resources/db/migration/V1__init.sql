-- =============================================================================
-- FinLedger :: V1__init.sql
-- Initial schema: users, financial_records, audit_log
--
-- Notes:
--   • gen_random_uuid() is built-in from PostgreSQL 13+; no extension required.
--   • All TIMESTAMP columns use WITH TIME ZONE (TIMESTAMPTZ) to avoid silent
--     timezone-related bugs across environments.
--   • CHECK constraints on ENUMs keep bad data out without a separate PG type,
--     preserving portability and making future value additions a single ALTER.
--   • DECIMAL(19,4) maps directly to Java BigDecimal(precision=19, scale=4).
-- =============================================================================


-- =============================================================================
-- 0. EXTENSIONS
-- =============================================================================

-- pgcrypto provides gen_random_uuid() on PG < 13 if needed; safe to run on 13+.
CREATE EXTENSION IF NOT EXISTS pgcrypto;


-- =============================================================================
-- 1. USERS
-- =============================================================================

CREATE TABLE users (
    id            UUID                        NOT NULL  DEFAULT gen_random_uuid(),
    email         VARCHAR(255)                NOT NULL,
    password_hash VARCHAR(255)                NOT NULL,
    role          VARCHAR(20)                 NOT NULL,
    status        VARCHAR(20)                 NOT NULL  DEFAULT 'ACTIVE',
    created_at    TIMESTAMP WITH TIME ZONE    NOT NULL  DEFAULT now(),
    updated_at    TIMESTAMP WITH TIME ZONE    NOT NULL  DEFAULT now(),

    -- ── Primary key ────────────────────────────────────────────────────────
    CONSTRAINT pk_users PRIMARY KEY (id),

    -- ── Unique constraints ──────────────────────────────────────────────────
    CONSTRAINT uq_users_email UNIQUE (email),

    -- ── Domain guards ───────────────────────────────────────────────────────
    CONSTRAINT chk_users_role   CHECK (role   IN ('ADMIN', 'ANALYST', 'VIEWER')),
    CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

-- Index already implied by the UNIQUE constraint on email, but an explicit
-- non-unique index is added for case-insensitive lookups via lower().
CREATE INDEX idx_users_email_lower ON users (lower(email));


-- =============================================================================
-- 2. FINANCIAL RECORDS
-- =============================================================================

CREATE TABLE financial_records (
    id              UUID                        NOT NULL  DEFAULT gen_random_uuid(),
    amount          DECIMAL(19, 4)              NOT NULL,
    type            VARCHAR(20)                 NOT NULL,
    category        VARCHAR(100),
    date            DATE                        NOT NULL,
    description     TEXT,
    idempotency_key VARCHAR(64)                 NOT NULL,
    created_by      UUID                        NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE    NOT NULL  DEFAULT now(),
    updated_at      TIMESTAMP WITH TIME ZONE    NOT NULL  DEFAULT now(),
    deleted_at      TIMESTAMP WITH TIME ZONE,
    version         INTEGER                     NOT NULL  DEFAULT 0,

    -- Primary key
    CONSTRAINT pk_financial_records PRIMARY KEY (id),

    -- ✅ Unique constraint (ONLY HERE)
    CONSTRAINT uq_financial_records_idempotency_key UNIQUE (idempotency_key),

    -- Foreign key
    CONSTRAINT fk_financial_records_created_by
        FOREIGN KEY (created_by) REFERENCES users (id)
        ON UPDATE CASCADE
        ON DELETE RESTRICT,

    -- Checks
    CONSTRAINT chk_financial_records_type
        CHECK (type IN ('INCOME', 'EXPENSE')),

    CONSTRAINT chk_financial_records_amount_positive
        CHECK (amount > 0),

    CONSTRAINT chk_financial_records_version_non_negative
        CHECK (version >= 0),

    CONSTRAINT chk_financial_records_deleted_after_created
        CHECK (deleted_at IS NULL OR deleted_at >= created_at)
);

-- Foreign-key index (PostgreSQL does NOT auto-create these)
CREATE INDEX idx_financial_records_created_by  ON financial_records (created_by);

-- Common query filters
CREATE INDEX idx_financial_records_date        ON financial_records (date);
CREATE INDEX idx_financial_records_type        ON financial_records (type);
CREATE INDEX idx_financial_records_category    ON financial_records (category);

-- Partial index: active-only records (the overwhelming majority of queries)
CREATE INDEX idx_financial_records_active
    ON financial_records (date, type, created_by)
    WHERE deleted_at IS NULL;


-- =============================================================================
-- 3. AUDIT LOG
-- =============================================================================

CREATE TABLE audit_log (
    id          BIGSERIAL                   NOT NULL,
    actor_id    UUID,                                  -- NULL for system/automated actions
    action      VARCHAR(20)                 NOT NULL,
    entity_type VARCHAR(100)                NOT NULL,
    entity_id   UUID                        NOT NULL,
    payload     JSONB,
    ip_address  VARCHAR(45),                           -- max length for a full IPv6 address
    timestamp   TIMESTAMP WITH TIME ZONE    NOT NULL  DEFAULT now(),

    -- ── Primary key ────────────────────────────────────────────────────────
    CONSTRAINT pk_audit_log PRIMARY KEY (id),

    -- ── Foreign keys ────────────────────────────────────────────────────────
    CONSTRAINT fk_audit_log_actor
        FOREIGN KEY (actor_id) REFERENCES users (id)
        ON UPDATE CASCADE
        ON DELETE SET NULL,     -- preserve history if a user is deleted

    -- ── Domain guards ───────────────────────────────────────────────────────
    CONSTRAINT chk_audit_log_action
        CHECK (action IN ('CREATE', 'UPDATE', 'DELETE'))
);

-- FK index
CREATE INDEX idx_audit_log_actor_id   ON audit_log (actor_id);

-- Typical audit queries: "all events for this entity" and "recent events"
CREATE INDEX idx_audit_log_entity     ON audit_log (entity_type, entity_id);
CREATE INDEX idx_audit_log_timestamp  ON audit_log (timestamp DESC);
CREATE INDEX idx_audit_log_action     ON audit_log (action);

-- GIN index on payload enables fast JSONB containment queries (@>, ?)
CREATE INDEX idx_audit_log_payload    ON audit_log USING GIN (payload);


-- =============================================================================
-- 4. TRIGGERS  –  auto-update updated_at
-- =============================================================================

-- Reusable trigger function; shared by any table with an updated_at column.
CREATE OR REPLACE FUNCTION fn_set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql AS
$$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION fn_set_updated_at();

CREATE TRIGGER trg_financial_records_updated_at
    BEFORE UPDATE ON financial_records
    FOR EACH ROW EXECUTE FUNCTION fn_set_updated_at();

-- audit_log is append-only; no updated_at trigger needed.


-- =============================================================================
-- END OF MIGRATION
-- =============================================================================
