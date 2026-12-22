# ADR-01: Modular monolith, not microservices

Status: Accepted (Phase 1 stack, restated for Phase 2)
Deciders: whole team

## Context
PayLink is a bill-payment backend with nine modules: accounts, catalog, payments, billers, fees, fraud, notifications, reconciliation, audit. One team of four, one repository, one deadline, one PostgreSQL database, one Spring Boot application. The heaviest flows touch several modules in one step: paying a bill holds funds in accounts, creates the payment, calls the biller, takes the fee. Phase 2 adds notifications and reconciliation, both driven by events. Before Phase 2 code we had to settle one question: do the modules become separately deployed services?

## Decision
We keep a single Spring Boot application, one process, one deployable. Modules are packages with owned tables (architecture.md §2), and the §4 rule holds: no module imports another module's classes. Inside the application the shape is hexagonal: domain and application code in the middle, adapters at the edge (one BillerAdapter per biller, one sender per notification channel, the settlement file reader). Everything that talks to the outside world sits behind an interface.

## Consequences
- One build, one run, one log. docker compose up plus ./mvnw test runs the whole system.
- A payment that touches accounts, fees and billers is one local transaction. No saga, no compensating action for money movement.
- Failure stays local: a slow biller call blocks a thread, not a chain of services. Biller adapters are isolated by their own pool (architecture.md §11).
- Scaling is per application, not per module. Acceptable at NFR-02 (100 payments/second).
- Module boundaries are enforced by review and by the ownership table, not by the network. That is the real cost, and it is why ADR-02 exists.
- A defect in one module can take the whole application down.

## Alternatives considered
- Microservices, one per module. Rejected: nine deployables, nine pipelines, and the hold/pay/refund flow would need sagas or two-phase commit for money that currently moves in one transaction. Four people, one deadline.
- Modular monolith with a separate schema per module. Rejected in ADR-03.
- Serverless functions per use case. Rejected: cold starts on the payment path, and a ledger plus a state machine do not fit stateless functions.

## Traceability
architecture.md §1, §2, §4, §8. stack-decision.md. The nine packages under src/main/java/com/paylink