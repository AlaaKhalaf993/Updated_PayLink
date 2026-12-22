-- Demo data: one verified customer with 2000.00 EGP, a fee rule and the daily limits.
-- Safe to run more than once. Not a Flyway migration on purpose.

INSERT INTO accounts (id, full_name, mobile_number, email, password_hash, role,
                      verification_level, is_blocked)
VALUES ('00000000-0000-0000-0000-0000000000d1', 'Demo Customer', '01000000001',
        'demo.customer@paylink.test', 'demo-not-a-real-hash', 'CUSTOMER', 'VERIFIED', FALSE)
ON CONFLICT DO NOTHING;

INSERT INTO wallets (id, account_id, wallet_type, currency)
VALUES ('00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-0000000000d1',
        'CUSTOMER', 'EGP')
ON CONFLICT DO NOTHING;

INSERT INTO ledger_entries (id, wallet_id, entry_type, available_delta, held_delta)
VALUES ('00000000-0000-0000-0000-0000000000f1', '00000000-0000-0000-0000-0000000000e1',
        'TOPUP', 2000.00, 0)
ON CONFLICT DO NOTHING;

INSERT INTO top_ups (id, wallet_id, funding_source, amount, status, ledger_entry_id)
VALUES ('00000000-0000-0000-0000-0000000000f2', '00000000-0000-0000-0000-0000000000e1',
        'SIMULATED_CARD', 2000.00, 'SUCCESS', '00000000-0000-0000-0000-0000000000f1')
ON CONFLICT DO NOTHING;

-- ElectroCo: fixed fee of 2.50 EGP (the other billers use the default fee).
INSERT INTO fee_rules (id, biller_id, fee_type, fixed_amount, is_active)
VALUES ('00000000-0000-0000-0000-0000000000a2', '00000000-0000-0000-0000-0000000000b1',
        'FIXED', 2.50, TRUE)
ON CONFLICT DO NOTHING;

INSERT INTO limit_rules (id, rule_name, value) VALUES
    ('00000000-0000-0000-0000-0000000000a3', 'DAILY_BASIC', 5000.00),
    ('00000000-0000-0000-0000-0000000000a4', 'DAILY_VERIFIED', 20000.00)
ON CONFLICT DO NOTHING;
