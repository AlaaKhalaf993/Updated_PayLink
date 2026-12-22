# ADR-05: Reconciliation of a settlement file

- Status: Accepted and implemented as of 18 Dec 2026: the key is (biller, file date, file reference), carried on `SettlementFileReceived` with a column and a unique constraint.
- Module: `reconciliation` (owner: Person 4)
- Related: ADR-07 (idempotency)

## Context

The biller is the only party that knows what it actually settled. Once a day it sends a settlement file listing its references, amounts and statuses. Reconciliation compares that file to our payments, uses it to resolve the payments whose outcome we never learned, and produces one report that names every difference a human should look at.

## Decision

Each received file becomes one `settlement_files` row and one report. Each line becomes a `settlement_records` row and is matched to a payment by `biller_reference`, the biller's own identifier for the payment.

Per line:

- No payment with that reference: recorded as `UNKNOWN_REFERENCE`, flagged for review. No payment is touched. This is the most dangerous difference there is, because the biller is reporting money it moved and we have no record of it.
- Payment is `UNKNOWN` and the line is present: resolved as settled, counted as matched. The file is the evidence we were waiting for.
- Payment is `FAILED` but the biller settled it: `SETTLED_BUT_FAILED`.
- Amounts differ: `AMOUNT_MISMATCH`.
- Otherwise: matched.

Per file, after the lines: every payment still `UNKNOWN` that the file did not mention becomes `UNKNOWN_NOT_IN_FILE` and is resolved as failed.

A file that was already reconciled returns its existing report instead of running again.

## Decided, not yet implemented: two files for one biller on one day

Bills get corrected and files get resent after a failure, so a biller may legitimately send more than one file for the same date. Today the key is (biller, file date), so a second file is treated as already reconciled and skipped, which would silently drop a correction.

The decision is to key on (biller, file date, biller file reference) and keep the idempotency on that triple: the same file sent twice is ignored, a different file on the same day is processed.

This is not done, and it is not a docs change:
1. `SettlementFileReceived` in `shared` needs a file reference field. It is a published contract, so the billers side has to send it.
2. `settlement_files` needs a `biller_file_ref` column and a unique constraint on (biller_id, file_date, biller_file_ref).
3. `SettlementFileRepository` gets `findByBillerIdAndFileDateAndBillerFileRef`, and `SettlementFile` a field.
4. The tests that build the event need the new argument.

## Alternatives rejected

- **Match by amount and date instead of reference.** Amounts repeat across customers and across a day; two different payments can be identical. The reference is the only field the biller guarantees to be unique per payment.
- **Skip a line whose reference we do not know.** The difference then disappears from the report, which is the one case where it matters most.

## Consequences

- A settlement line can now be recorded without a payment. `reconciliation_differences.payment_id` is nullable for exactly that case, and the row still carries the settlement record, so the biller's line is traceable.
- `difference_type` is constrained in the database. Adding `UNKNOWN_REFERENCE` needed a migration, not just an enum constant; the constraint is the thing that enforces the allowed set.
- Every difference is flagged for review by default. Nothing in reconciliation changes a payment's state on its own except the two `UNKNOWN` resolutions, which are the whole point of the file.
- The report counts differences, not their kind. Reading which kind means reading the difference rows.