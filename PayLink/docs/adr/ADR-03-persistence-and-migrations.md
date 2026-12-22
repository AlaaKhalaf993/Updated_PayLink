# ADR-03: One PostgreSQL database, schema owned by Flyway

Status: Accepted
Deciders: team (Phase 1 stack, restated for Phase 2)

## Context
The ER has about twenty tables across nine modules. Some tables are written by one module and read by another (the ledger is written by accounts, read by fees and by reports), and they hold money. Tests must run without a Docker daemon in the loop. The earlier setting ddl-auto=update let Hibernate change the schema, so a developer's database and CI could drift without anyone noticing.

## Decision
1. One PostgreSQL database, one schema, shared by all modules. Not schema per module.
2. Flyway owns the schema. Applied files: V1 (tables), V2__catalog_seed.sql (four billers and their services), V3__notifications_recipient_and_reason.sql. A change is a new file; an applied file is never edited.
3. spring.jpa.hibernate.ddl-auto=validate. The entity mapping must match the migration or the application does not start. Tests run the same migrations on H2.
4. Money is NUMERIC(19,2) in the database and Money(BigDecimal, scale 2) in code. No double.
5. Balances are computed from ledger_entries deltas (available_delta, held_delta), never stored in a balance column. Balance = sum of the deltas (NFR-01, FR-5).

## Consequences
- One migration history for the system, and ./mvnw test proves schema and mappings agree.
- A module can technically read another module's table. What stops it is ADR-02 and the ownership table, not the database.
- Every column change is a migration plus a coordinated deploy. Fine for four people, and it is what makes validate worth having.
- Reporting queries can join across modules, which keeps reconciliation and the daily totals cheap to write.
- The ledger is append-only and grows without bound. Nothing in Phase 2 prunes or archives it.

## Alternatives considered
- Schema per module, same instance. Rejected: cross-schema foreign keys, and the fee, commission and reporting queries would need cross-schema grants and joins anyway, so it buys isolation on paper only.
- One database per module. Rejected: the same distributed-transaction problem as microservices (ADR-01).
- ddl-auto=update. Rejected: no history, no reproducibility, and it hid drift. This is the setting we replaced.
- A stored balance column updated on every entry. Rejected: two sources of truth, while the ERD note and US-05.2 both say the balance comes from the ledger.

## Traceability
stack-decision.md, architecture.md §2 and §11 (NFR-01). application.properties (ddl-auto=validate). src/main/resources/db/migration/V1..V3. Money.java. ERD v2 (ledger_entries, available_delta, held_delta).