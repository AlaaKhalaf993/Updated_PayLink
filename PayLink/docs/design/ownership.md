# Ownership

Each module has exactly one owner. The owner answers for its code, its tests and its row in the report.

Status column: what the code in `main` actually does as of 18 Dec 2026, not what is planned.

| Module | Package | Owner | Tables it owns | Publishes | Consumes | Status (18 Dec) |
| --- | --- | --- | --- | --- | --- | --- |
| accounts | com.paylink.accounts | Alaa | accounts, wallets, ledger_entries, holds, top_ups | none | none | implemented (hexagonal); tests run on CI. Implements `shared.AccountContacts` for the notification path |
| catalog | com.paylink.catalog | Alaa | billers, biller_services, biller_required_fields | none | none | implemented; catalog validation/status work is in Alaa's PR history |
| payments | com.paylink.payments | Abdelrahman | payments, payment_status_history, idempotency_records, refund_requests | PaymentEvent (through `PaymentEventPublisher`) | BillerResult | state machine and orchestration implemented; publishes through the in-process or Rabbit publisher |
| billers | com.paylink.billers | Shaza | biller_callbacks, requery_attempts | SettlementFileReceived (not yet: no publisher in main) | none | adapters implemented (AquaCo, ElectroCo, TopUpNet); settlement-file parsing still not in main, so nothing publishes `SettlementFileReceived` yet |
| fees | com.paylink.fees | Alaa | fee_rules, promotions, commissions | none | PaymentEvent (commission) | implemented; agent commission listener wired to the same event |
| fraud | com.paylink.fraud | Alaa | limit_rules, fraud_configuration | none | none | implemented |
| notifications | com.paylink.notifications | Mariam Mohamed Ali | notifications | none | PaymentEvent (in-process listener, or the broker queue when enabled) | implemented: observer, dispatcher with retries, real contact details, event-id dedupe on the broker path |
| reconciliation | com.paylink.reconciliation | Mariam Mohamed Ali | settlement_files, settlement_records, reconciliation_reports, reconciliation_differences | none | SettlementFileReceived | implemented: intake endpoint publishes the event, service reconciles, report endpoints read it back; payments port is real when `paylink.payments.enabled=true` |
| audit (cross-cutting) | com.paylink.shared (`AuditLogService`) | Alaa | audit_logs | none | none | implemented |
| broker (cross-cutting) | com.paylink.shared.broker | Mariam Mohamed Ali | none | PaymentEvent to the exchange | PaymentEvent from the queue | implemented: topology, JSON converter, publisher and two consumers; off unless `paylink.broker.enabled=true` |

Rules: a module reads and writes only its own tables; other modules talk to it through its public interface or an event. The files that still break the first rule are listed in `architecture.md` section 4.4, so the report should not claim the rule holds without that caveat.

Documented exceptions to the rule above (read-only SQL, no writes to another module's table):

- `accounts` reads `payments.fee_amount` and `payments.customer_account_id` when a hold is captured, because `WalletPort.captureHold(paymentId)` carries no fee.
- `fees` reads `billers`, `biller_services` (service code to biller) and, for commission, `payments.agent_account_id`.
- `fraud` reads `payments` (daily total and velocity count) and `accounts` (verification level, block status).

## The shared contracts, and who owns them

| Contract | Where | Owner | Implemented by |
| --- | --- | --- | --- |
| `PaymentEvent` | `com.paylink.shared` | Abdelrahman (payments) | published by payments, consumed by notifications and fees |
| `PaymentEventPublisher` | `com.paylink.payments` | Abdelrahman | in-process and Rabbit, chosen in `PaymentConfig` |
| `AccountContacts` | `com.paylink.shared` | Mariam Mohamed Ali | `accounts` (`AccountsContactAdapter`) |
| `SettlementFileReceived` | `com.paylink.shared` | Shaza (billers) | will be published by billers once settlement ingestion lands; the reconciliation intake endpoint publishes the same event today so the documented path runs |
| `AuditLogService` | `com.paylink.shared` | Alaa | used by every module |
