-- Load-test customers for NFR-02. Safe to run more than once.
-- 1200 verified customers, each with 500.00 EGP. Five payments of 12.50 per customer fit
-- inside the balance, the 20000.00 daily limit, and the velocity rule, which blocks an
-- account after five payments in sixty seconds.

INSERT INTO accounts (id, full_name, mobile_number, email, password_hash, role,
                      verification_level, is_blocked)
SELECT ('0000aaaa-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       'Load Customer ' || g,
       '0109' || lpad(g::text, 7, '0'),
       'load' || g || '@paylink.test',
       'load-not-a-real-hash', 'CUSTOMER', 'VERIFIED', FALSE
FROM generate_series(1, 1200) g
ON CONFLICT DO NOTHING;

INSERT INTO wallets (id, account_id, wallet_type, currency)
SELECT ('0000bbbb-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       ('0000aaaa-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       'CUSTOMER', 'EGP'
FROM generate_series(1, 1200) g
ON CONFLICT DO NOTHING;

INSERT INTO ledger_entries (id, wallet_id, entry_type, available_delta, held_delta)
SELECT ('0000cccc-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       ('0000bbbb-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       'TOPUP', 500.00, 0
FROM generate_series(1, 1200) g
ON CONFLICT DO NOTHING;

INSERT INTO top_ups (id, wallet_id, funding_source, amount, status, ledger_entry_id)
SELECT ('0000dddd-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       ('0000bbbb-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid,
       'SIMULATED_CARD', 500.00, 'SUCCESS',
       ('0000cccc-0000-0000-0000-' || lpad((900000 + g)::text, 12, '0'))::uuid
FROM generate_series(1, 1200) g
ON CONFLICT DO NOTHING;
