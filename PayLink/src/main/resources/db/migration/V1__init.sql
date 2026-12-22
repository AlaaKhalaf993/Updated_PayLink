-- V1: PayLink schema, from docs/design/er.puml (names follow glossary.md).
-- Balances are never stored: they are computed from ledger_entries.

CREATE TABLE accounts (
    id                 UUID PRIMARY KEY,
    full_name          VARCHAR(255) NOT NULL,
    mobile_number      VARCHAR(30)  NOT NULL UNIQUE,
    email              VARCHAR(255) NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    role               VARCHAR(20)  NOT NULL
        CHECK (role IN ('CUSTOMER', 'AGENT', 'ADMIN', 'SUPPORT')),
    verification_level VARCHAR(20)  NOT NULL
        CHECK (verification_level IN ('BASIC', 'VERIFIED')),
    is_blocked         BOOLEAN      NOT NULL DEFAULT FALSE,
    blocked_until      TIMESTAMP,
    block_reason       VARCHAR(255),
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE wallets (
    id          UUID PRIMARY KEY,
    account_id  UUID UNIQUE REFERENCES accounts (id),
    wallet_type VARCHAR(20) NOT NULL
        CHECK (wallet_type IN ('CUSTOMER', 'AGENT', 'SYSTEM')),
    currency    VARCHAR(3)  NOT NULL DEFAULT 'EGP' CHECK (currency = 'EGP'),
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE billers (
    id        UUID PRIMARY KEY,
    name      VARCHAR(100) NOT NULL,
    category  VARCHAR(20)  NOT NULL
        CHECK (category IN ('ELECTRICITY', 'WATER', 'MOBILE', 'INTERNET')),
    protocol  VARCHAR(50)  NOT NULL,
    is_active BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE biller_services (
    id         UUID PRIMARY KEY,
    biller_id  UUID          NOT NULL REFERENCES billers (id),
    name       VARCHAR(100)  NOT NULL,
    min_amount NUMERIC(19,2) NOT NULL,
    max_amount NUMERIC(19,2) NOT NULL,
    is_active  BOOLEAN       NOT NULL DEFAULT TRUE,
    CHECK (min_amount > 0 AND max_amount >= min_amount)
);

CREATE TABLE biller_required_fields (
    id                UUID PRIMARY KEY,
    biller_service_id UUID        NOT NULL REFERENCES biller_services (id),
    field_name        VARCHAR(50) NOT NULL,
    field_type        VARCHAR(30) NOT NULL,
    is_required       BOOLEAN     NOT NULL DEFAULT TRUE
);

CREATE TABLE payments (
    id                  UUID PRIMARY KEY,
    reference           VARCHAR(64)   NOT NULL UNIQUE,
    customer_account_id UUID          NOT NULL REFERENCES accounts (id),
    agent_account_id    UUID          REFERENCES accounts (id),
    wallet_id           UUID          NOT NULL REFERENCES wallets (id),
    biller_service_id   UUID          NOT NULL REFERENCES biller_services (id),
    biller_account_ref  VARCHAR(100)  NOT NULL,
    idempotency_key     VARCHAR(100)  NOT NULL,
    amount              NUMERIC(19,2) NOT NULL,
    fee_amount          NUMERIC(19,2) NOT NULL,
    total_amount        NUMERIC(19,2) NOT NULL,
    status              VARCHAR(20)   NOT NULL
        CHECK (status IN ('INITIATED', 'FUNDS_HELD', 'SENT_TO_BILLER', 'COMPLETED',
                          'FAILED', 'UNKNOWN', 'REJECTED', 'REFUNDED')),
    failure_reason      VARCHAR(255),
    created_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (total_amount = amount + fee_amount)
);

CREATE TABLE refund_requests (
    id                      UUID PRIMARY KEY,
    payment_id              UUID          NOT NULL REFERENCES payments (id),
    requested_by_account_id UUID          NOT NULL REFERENCES accounts (id),
    decided_by_account_id   UUID          REFERENCES accounts (id),
    reason                  VARCHAR(1000) NOT NULL,
    status                  VARCHAR(20)   NOT NULL
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    decision_reason         VARCHAR(1000),
    created_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at              TIMESTAMP
);

CREATE TABLE ledger_entries (
    id                UUID PRIMARY KEY,
    wallet_id         UUID          NOT NULL REFERENCES wallets (id),
    payment_id        UUID          REFERENCES payments (id),
    refund_request_id UUID          REFERENCES refund_requests (id),
    entry_type        VARCHAR(20)   NOT NULL
        CHECK (entry_type IN ('TOPUP', 'DEBIT', 'CREDIT', 'HOLD', 'HOLD_RELEASE',
                              'FEE_INCOME', 'COMMISSION', 'REVERSAL')),
    available_delta   NUMERIC(19,2) NOT NULL DEFAULT 0,
    held_delta        NUMERIC(19,2) NOT NULL DEFAULT 0,
    reverses_entry_id UUID          REFERENCES ledger_entries (id),
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE holds (
    id          UUID PRIMARY KEY,
    wallet_id   UUID          NOT NULL REFERENCES wallets (id),
    payment_id  UUID          NOT NULL REFERENCES payments (id),
    amount      NUMERIC(19,2) NOT NULL,
    status      VARCHAR(20)   NOT NULL
        CHECK (status IN ('ACTIVE', 'RELEASED', 'CAPTURED')),
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP
);

CREATE TABLE top_ups (
    id              UUID PRIMARY KEY,
    wallet_id       UUID          NOT NULL REFERENCES wallets (id),
    funding_source  VARCHAR(30)   NOT NULL
        CHECK (funding_source IN ('SIMULATED_CARD', 'AGENT_CASH')),
    amount          NUMERIC(19,2) NOT NULL,
    status          VARCHAR(20)   NOT NULL
        CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    ledger_entry_id UUID          REFERENCES ledger_entries (id),
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE payment_status_history (
    id          UUID PRIMARY KEY,
    payment_id  UUID        NOT NULL REFERENCES payments (id),
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    changed_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    note        VARCHAR(255)
);

CREATE TABLE idempotency_records (
    id              UUID PRIMARY KEY,
    account_id      UUID          NOT NULL REFERENCES accounts (id),
    idempotency_key VARCHAR(100)  NOT NULL,
    request_hash    VARCHAR(128)  NOT NULL,
    stored_response VARCHAR(4000),
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at      TIMESTAMP     NOT NULL,
    UNIQUE (account_id, idempotency_key)
);

CREATE TABLE biller_callbacks (
    id              UUID PRIMARY KEY,
    payment_id      UUID        NOT NULL REFERENCES payments (id),
    biller_id       UUID        NOT NULL REFERENCES billers (id),
    callback_status VARCHAR(20) NOT NULL
        CHECK (callback_status IN ('success', 'failed')),
    received_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_duplicate    BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE TABLE requery_attempts (
    id           UUID PRIMARY KEY,
    payment_id   UUID        NOT NULL REFERENCES payments (id),
    attempt_no   INT         NOT NULL CHECK (attempt_no BETWEEN 1 AND 3),
    result       VARCHAR(50) NOT NULL,
    attempted_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (payment_id, attempt_no)
);

CREATE TABLE fee_rules (
    id                  UUID PRIMARY KEY,
    biller_id           UUID          NOT NULL REFERENCES billers (id),
    fee_type            VARCHAR(20)   NOT NULL
        CHECK (fee_type IN ('FIXED', 'PERCENTAGE', 'TIERED')),
    fixed_amount        NUMERIC(19,2),
    percentage          NUMERIC(19,2),
    min_fee             NUMERIC(19,2),
    tier_threshold      NUMERIC(19,2),
    fee_below_threshold NUMERIC(19,2),
    fee_above_threshold NUMERIC(19,2),
    is_active           BOOLEAN       NOT NULL DEFAULT TRUE,
    updated_by          UUID          REFERENCES accounts (id),
    updated_at          TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE promotions (
    id           UUID PRIMARY KEY,
    biller_id    UUID          NOT NULL REFERENCES billers (id),
    start_date   TIMESTAMP     NOT NULL,
    end_date     TIMESTAMP     NOT NULL,
    fee_override NUMERIC(19,2) NOT NULL DEFAULT 0,
    CHECK (end_date >= start_date)
);

CREATE TABLE commissions (
    id               UUID PRIMARY KEY,
    payment_id       UUID          NOT NULL UNIQUE REFERENCES payments (id),
    agent_account_id UUID          NOT NULL REFERENCES accounts (id),
    amount           NUMERIC(19,2) NOT NULL,
    ledger_entry_id  UUID          REFERENCES ledger_entries (id),
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE limit_rules (
    id         UUID PRIMARY KEY,
    rule_name  VARCHAR(50)   NOT NULL UNIQUE
        CHECK (rule_name IN ('DAILY_BASIC', 'DAILY_VERIFIED', 'VELOCITY_COUNT',
                             'VELOCITY_WINDOW_SECONDS', 'VELOCITY_BLOCK_MINUTES')),
    value      NUMERIC(19,2) NOT NULL CHECK (value >= 0),
    updated_by UUID          REFERENCES accounts (id),
    updated_at TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE notifications (
    id              UUID PRIMARY KEY,
    account_id      UUID          NOT NULL REFERENCES accounts (id),
    payment_id      UUID          REFERENCES payments (id),
    channel         VARCHAR(10)   NOT NULL
        CHECK (channel IN ('SMS', 'PUSH', 'EMAIL')),
    message         VARCHAR(1000) NOT NULL,
    status          VARCHAR(20)   NOT NULL
        CHECK (status IN ('PENDING', 'SENT', 'UNDELIVERED')),
    retry_count     INT           NOT NULL DEFAULT 0
        CHECK (retry_count BETWEEN 0 AND 3),
    last_attempt_at TIMESTAMP,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE settlement_files (
    id          UUID PRIMARY KEY,
    biller_id   UUID      NOT NULL REFERENCES billers (id),
    file_date   TIMESTAMP NOT NULL,
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE settlement_records (
    id                 UUID PRIMARY KEY,
    settlement_file_id UUID          NOT NULL REFERENCES settlement_files (id),
    payment_id         UUID          REFERENCES payments (id),
    biller_reference   VARCHAR(100)  NOT NULL,
    amount             NUMERIC(19,2) NOT NULL,
    biller_status      VARCHAR(30)   NOT NULL
);

CREATE TABLE reconciliation_reports (
    id                 UUID PRIMARY KEY,
    settlement_file_id UUID      NOT NULL UNIQUE REFERENCES settlement_files (id),
    report_date        TIMESTAMP NOT NULL,
    matched_count      INT       NOT NULL DEFAULT 0,
    mismatch_count     INT       NOT NULL DEFAULT 0,
    created_at         TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE reconciliation_differences (
    id                       UUID PRIMARY KEY,
    reconciliation_report_id UUID        NOT NULL REFERENCES reconciliation_reports (id),
    settlement_record_id     UUID        REFERENCES settlement_records (id),
    payment_id               UUID        REFERENCES payments (id),
    difference_type          VARCHAR(30) NOT NULL
        CHECK (difference_type IN ('SETTLED_BUT_FAILED', 'UNKNOWN_NOT_IN_FILE',
                                   'AMOUNT_MISMATCH')),
    flagged_for_review       BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE TABLE audit_logs (
    id               UUID PRIMARY KEY,
    actor_account_id UUID          NOT NULL REFERENCES accounts (id),
    ledger_entry_id  UUID          REFERENCES ledger_entries (id),
    action           VARCHAR(100)  NOT NULL,
    entity_type      VARCHAR(50)   NOT NULL,
    entity_id        UUID          NOT NULL,
    reason           VARCHAR(1000) NOT NULL,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_ledger_entries_wallet ON ledger_entries (wallet_id);
CREATE INDEX idx_ledger_entries_payment ON ledger_entries (payment_id);
CREATE INDEX idx_holds_wallet_status ON holds (wallet_id, status);
CREATE INDEX idx_payments_customer_created ON payments (customer_account_id, created_at);
CREATE INDEX idx_payments_status ON payments (status);
CREATE INDEX idx_payment_history_payment ON payment_status_history (payment_id);
CREATE INDEX idx_notifications_account ON notifications (account_id);
CREATE INDEX idx_biller_callbacks_payment ON biller_callbacks (payment_id);
CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);
