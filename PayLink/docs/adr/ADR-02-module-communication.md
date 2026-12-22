# ADR-02: Module communication and the event transport

- Status: Accepted. Implemented both ways as of 18 Dec 2026: in-process by default, RabbitMQ when `paylink.broker.enabled=true`. The contract did not change.
- Source: `docs/design/architecture.md` §8, `docs/design/stack-decision.md`
- Modules affected: `notifications`, `reconciliation` (consumers), `payments` (publisher)

## Context

The system is one Spring Boot deployable with nine module packages. Modules own their tables and must not read each other's data. Notifications and Reconciliation both need to know that a payment changed state, and neither may hold up the payment while it works.

## Decision

One deployable, and modules communicate through domain events whose contract is `PaymentEvent` in the `shared` module: payment id, account id, reference, amount, new status, failure reason, occurred at. Cross-module reads go through a port owned by the consumer, never through another module's tables.

The transport is deliberately a replaceable detail. Today the events are published in-process through Spring's application event publisher, after the payment transaction commits. Phase 2 moves Notifications and Reconciliation onto RabbitMQ in docker compose, and only the transport changes: `PaymentEvent` stays the same record, the publishers and listeners keep their signatures.

## Alternatives rejected

- **Direct calls between modules.** Every call site would have to change when the broker arrives, and the caller would wait for the notification to finish. The whole point of the event is that the payment does not wait.
- **Microservices per module.** The money flow crosses accounts, payments and billers; splitting it would turn one local transaction into a saga with compensations. Too much for a year project, and it would weaken the guarantee that a hold and its ledger entry are atomic.

## Consequences

- **The broker is not built yet.** Until it is, the transport is in-process and the delivery guarantee is the weak one described in ADR-06. The report must not claim RabbitMQ is running; it may claim the transport is designed to move there and that the contract does not change.
- The broker brings an operational dependency: a RabbitMQ container, credentials, and connection handling in docker compose. Docker compose is Person 1's area, so that part is theirs, not Person 4's.
- Both consumers become asynchronous and must tolerate a duplicate delivery, which is the idempotency work in ADR-07.
- Ordering across events is not guaranteed on a broker. Nothing in Notifications or Reconciliation may depend on seeing `SENT_TO_BILLER` before `COMPLETED`.
- `PaymentEvent` is a published contract. Adding a field is safe if consumers ignore unknown fields; renaming one breaks both transports at once.

## Inferred / to confirm

- Whether the broker is a hard requirement of the brief or a plan the team set itself. `architecture.md` §8 and `stack-decision.md` both say Phase 2, but I have not read the brief's own wording. Person 1 owns docker compose, so they should confirm the scope.