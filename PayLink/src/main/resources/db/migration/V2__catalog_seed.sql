-- V2: catalog codes, SYSTEM wallet (D-18) and the four billers with one service each.
-- Limits (5 and 10,000 EGP) come from FR-18 / D-07.
-- Fee rules and limit rules are not seeded here: waiting for the team.

ALTER TABLE billers ADD COLUMN code VARCHAR(30);
ALTER TABLE biller_services ADD COLUMN code VARCHAR(30);

INSERT INTO billers (id, name, category, protocol, is_active, code) VALUES
    ('00000000-0000-0000-0000-0000000000b1', 'ElectroCo', 'ELECTRICITY', 'REST_JSON', TRUE, 'ELECTROCO'),
    ('00000000-0000-0000-0000-0000000000b2', 'AquaCo', 'WATER', 'SOAP_XML', TRUE, 'AQUACO'),
    ('00000000-0000-0000-0000-0000000000b3', 'TopUpNet', 'MOBILE', 'REST_ASYNC', TRUE, 'TOPUPNET'),
    ('00000000-0000-0000-0000-0000000000b4', 'NetCo', 'INTERNET', 'CSV_FILE', TRUE, 'NETCO');

INSERT INTO biller_services (id, biller_id, name, min_amount, max_amount, is_active, code) VALUES
    ('00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000b1',
     'Electricity bill', 5.00, 10000.00, TRUE, 'ELECTRICITY'),
    ('00000000-0000-0000-0000-0000000000c2', '00000000-0000-0000-0000-0000000000b2',
     'Water bill', 5.00, 10000.00, TRUE, 'WATER'),
    ('00000000-0000-0000-0000-0000000000c3', '00000000-0000-0000-0000-0000000000b3',
     'Mobile top-up', 5.00, 10000.00, TRUE, 'MOBILE_TOP_UP'),
    ('00000000-0000-0000-0000-0000000000c4', '00000000-0000-0000-0000-0000000000b4',
     'Internet bill', 5.00, 10000.00, TRUE, 'INTERNET');

ALTER TABLE billers ALTER COLUMN code SET NOT NULL;
ALTER TABLE biller_services ALTER COLUMN code SET NOT NULL;
ALTER TABLE billers ADD CONSTRAINT uq_billers_code UNIQUE (code);
ALTER TABLE biller_services ADD CONSTRAINT uq_biller_services_code UNIQUE (code);

INSERT INTO wallets (id, account_id, wallet_type, currency) VALUES
    ('00000000-0000-0000-0000-0000000000a1', NULL, 'SYSTEM', 'EGP');
