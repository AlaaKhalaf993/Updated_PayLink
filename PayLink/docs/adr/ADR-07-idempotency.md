# ADR-07: Idempotency sits at the payment request, not at the ledger

Status: Accepted in principle; implementation is Person 2's (payments)
Deciders: team (requirements Q-03); the replay behaviour below is inferred

## Context
Question Q-03 in the requirements asks whether the same payment request can be sent twice. It can: a customer double-taps, the mobile client retries after a timeout, or the biller's callback arrives twice. Any of those, without a guard, either charges twice or leaves two payments for one bill. The ledger is append-only, so a duplicate post is not an error the database catches; it is just two entries that both look valid.

## Decision
1. Every payment carries an idempotency_key (payments.idempotency_key, NOT NULL) supplied with the request.
2. The ER keeps idempotency_records alongside the payment (account, created, expiry), so the second request is recognised before any money moves.
3. A repeated request returns the original payment instead of creating a second one. The customer sees one bill and one reference.
4. Reconciliation is idempotent per settlement file (biller_id, file_date), not per line (ADR-05), so a re-sent file cannot double-count.
5. The guard lives at the request boundary. The ledger stays a plain append-only record with no uniqueness games.

## Consequences
- A retried request cannot charge twice, which is the only property that matters to a customer.
- Keys expire (idempotency_records has an expiry), so a replay after the window creates a new payment. The window has to be longer than any client retry.
- The guarantee is only as good as the caller: a client that generates a fresh key per attempt gets no protection.
- Duplicate protection costs one lookup per payment, before the hold.
- Settlement replay is covered separately by ADR-05, so there are two idempotency mechanisms, each at the boundary where duplicates actually arrive.

## Alternatives considered
- A unique constraint on (account, amount, time window). Rejected: two genuine payments of the same amount a minute apart are normal, and this would reject the second.
- Dedupe inside the biller adapter. Rejected: too late, the hold is already placed.
- Let the ledger reject duplicates. Rejected: the ledger has no notion of "the same request", only entries.

## Traceability
Requirements Q-03, glossary (Payment Processing owns "Payment life cycle, idempotency, orchestration"), ERD v2 (payments.idempotency_key, idempotency_records). Reconciliation side: ADR-05.

## Note on the inferred part
The requirements resolve Q-03 in a decision entry, but the code is in the payments module and was not reviewed for this pack. What is inferred here: that a replay returns the original payment rather than an error, that the key is client-supplied, and that keys expire. Confirm all three with the payments owner before this ADR goes in the report.