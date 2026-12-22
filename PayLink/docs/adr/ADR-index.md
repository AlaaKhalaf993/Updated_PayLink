# PayLink ADRs: index

Architecture decision records for the PayLink bill-payment system (Java 21, Spring Boot, PostgreSQL, modular monolith). One file per decision.

Where these live: `docs/adr/`. In the report they are an appendix to section 7 (Decisions): the D-01..D-20 entries stay the product rules, these records say how the architecture decisions were reached and what they cost. No ADR restates a D entry.

## The three the architecture document requires

`docs/architecture.md` §8 names exactly these three, and the brief asks for three at least, so these are the ones that belong in the body of the report:

| ADR | Title | The decision |
|---|---|---|
| ADR-01 | Modular monolith, not microservices | One deployable, nine module packages with owned tables; microservices rejected because the money flow would need sagas. |
| ADR-02 | Module communication and the event transport | Modules publish `PaymentEvent` from `shared`; in-process by default, RabbitMQ when `paylink.broker.enabled=true`, contract unchanged either way. |
| ADR-03 | Persistence and migrations | One PostgreSQL schema owned by Flyway, `ddl-auto=validate`, money as `NUMERIC(19,2)`, balances from ledger deltas. |

## The six module-level ones

These are the decisions inside Notifications, Reconciliation and Payments. They go in the appendix, or under the module they belong to:

| ADR | Title | The decision |
|---|---|---|
| ADR-04 | Notification dispatch and retries | One dispatcher per channel, 3 retries (4 attempts), then `UNDELIVERED` with a reason. Notification retries only: there are no payment retries. |
| ADR-05 | Reconciliation of a settlement file | One report per file, match by `biller_reference`, four difference types, `UNKNOWN` resolved both ways. Keyed on (biller, date, file reference). |
| ADR-06 | Event publication and the delivery guarantee | Publish in-transaction, consume after commit in a new transaction, no outbox: at-most-once in-process, at-least-once on the broker. |
| ADR-07 | Idempotency | The guard sits on the payment request, not on the append-only ledger; settlement replay is guarded per file. |
| ADR-08 | Payment state machine as one enum | One `PaymentStates` enum with a body per constant, not eight classes; illegal transitions throw. |
| ADR-09 | Error handling | Failures are stored values, a biller timeout stays `UNKNOWN`, side effects never propagate into the payment path. |

## How the ADRs serve the three architectural characteristics

`architecture.md` §11 names three characteristics for the system: modifiability, availability and performance. Each one is backed by named ADRs, not by a claim:

| Characteristic | What in the design delivers it | Where it is recorded |
|---|---|---|
| Modifiability | A module is replaced behind its own port or event, so a change stays inside one package. Changing the transport from in-process to RabbitMQ changed no producer and no consumer. Adding a notification channel is one `NotificationSender` and one factory branch. Adding a payment state is one enum constant with its own body. | ADR-01, ADR-02, ADR-04, ADR-08 |
| Availability | A dead SMS provider cannot fail or slow a payment: the observer runs after the commit, catches everything and only marks the row. A biller that never answers leaves the payment `UNKNOWN` instead of guessing, and reconciliation repairs it later in both directions. On the broker the delivery becomes at-least-once and the consumer drops a redelivery by `eventId`. | ADR-04, ADR-05, ADR-06, ADR-09 |
| Performance | The payment path is one transaction and one insert; notifications and commission work happen after it commits. Idempotency sits on the request so the ledger stays append-only and needs no scan. Moving the observer onto the broker takes the send and its retry pauses off the request thread, which removes the one performance cost ADR-06 recorded. | ADR-03, ADR-06, ADR-07, ADR-09 |

What this does **not** claim: there is still no outbox, so a process that dies between the commit and the send loses that notification (ADR-06). On the broker the loss window closes only for the publish side; the consumer side is at-least-once, not exactly-once.

## Settled by the team, no longer inferred

- Retries: notification retries only. Payment retries do not exist and are not required.
- The state machine is one enum with eight constants, not one class per state.
- Three ADRs is the minimum; the broker is in Phase 2.
- A settlement line whose reference we do not know is reported, not skipped. Decided, implemented, and enforced by a migration.

## Closed since the first draft

1. **The broker is built.** `PaymentEventPublisher` has two implementations, in-process and RabbitMQ, chosen by `paylink.broker.enabled`; `docker-compose.yml` runs RabbitMQ, and the topology plus the Jackson converter live in `shared/broker`. The contract did not change (ADR-02, ADR-06).
2. **Two settlement files for one biller on one day.** Implemented: the key is (biller, file date, file reference), carried on `SettlementFileReceived`, with a column and a unique constraint (ADR-05).
3. **No dedupe by event id on the notification path.** Implemented: the consumer keeps the event id on the notification row and drops a redelivery (ADR-06).

## Still open

1. **The class diagram still shows one class per state.** It needs updating to the enum, or the ADR cited where the diagram shows classes (ADR-08).
2. **No outbox.** Recorded as a known gap in ADR-06, not solved.

Prompt log: the whole pack was produced with AI help; entries 25-31 in `docs/prompt-log.md` cover the review fixes and the CI fixes.
