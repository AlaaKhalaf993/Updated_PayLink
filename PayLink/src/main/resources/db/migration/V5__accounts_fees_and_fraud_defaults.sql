-- Person 1 defaults. Existing migrations are immutable; all new settings are versioned here.

-- A payment can reserve its funds exactly once, even if two callers race.
CREATE UNIQUE INDEX uq_holds_payment_id ON holds (payment_id);

-- Fee defaults required by Student Brief section 2.6.
INSERT INTO fee_rules (id, biller_id, fee_type, fixed_amount, is_active)
SELECT '00000000-0000-0000-0000-000000000501', id, 'FIXED', 2.50, TRUE
FROM billers WHERE code = 'ELECTROCO';

INSERT INTO fee_rules (id, biller_id, fee_type, fixed_amount, is_active)
SELECT '00000000-0000-0000-0000-000000000502', id, 'FIXED', 2.50, TRUE
FROM billers WHERE code = 'AQUACO';

INSERT INTO fee_rules (id, biller_id, fee_type, percentage, min_fee, is_active)
SELECT '00000000-0000-0000-0000-000000000503', id, 'PERCENTAGE', 1.50, 1.00, TRUE
FROM billers WHERE code = 'TOPUPNET';

INSERT INTO fee_rules (id, biller_id, fee_type, tier_threshold, fee_below_threshold,
                       fee_above_threshold, is_active)
SELECT '00000000-0000-0000-0000-000000000504', id, 'TIERED', 200.00, 2.00, 4.00, TRUE
FROM billers WHERE code = 'NETCO';

-- Daily limits and velocity settings are database-controlled (FR-18, FR-19, FR-24).
INSERT INTO limit_rules (id, rule_name, value) VALUES
    ('00000000-0000-0000-0000-000000000511', 'DAILY_BASIC', 5000.00),
    ('00000000-0000-0000-0000-000000000512', 'DAILY_VERIFIED', 30000.00),
    ('00000000-0000-0000-0000-000000000513', 'VELOCITY_COUNT', 5),
    ('00000000-0000-0000-0000-000000000514', 'VELOCITY_WINDOW_SECONDS', 60),
    ('00000000-0000-0000-0000-000000000515', 'VELOCITY_BLOCK_MINUTES', 10);

CREATE TABLE fraud_configuration (
    id         UUID PRIMARY KEY,
    config_key VARCHAR(50) NOT NULL UNIQUE
        CHECK (config_key IN ('SINGLE_PAYMENT_MIN', 'SINGLE_PAYMENT_MAX')),
    value      NUMERIC(19,2) NOT NULL CHECK (value > 0),
    updated_by UUID REFERENCES accounts (id),
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO fraud_configuration (id, config_key, value) VALUES
    ('00000000-0000-0000-0000-000000000521', 'SINGLE_PAYMENT_MIN', 5.00),
    ('00000000-0000-0000-0000-000000000522', 'SINGLE_PAYMENT_MAX', 10000.00);
