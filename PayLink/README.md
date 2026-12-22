# PayLink

A digital wallet and bill payment backend for Egypt: a customer tops up a wallet and pays
electricity, water, mobile and internet bills through one API, while the system keeps the money
safe when a biller is slow, a callback arrives twice, or a payment is left in UNKNOWN.

Java 21, Spring Boot, PostgreSQL, Maven. Hexagonal modular monolith.

## Run it (2 commands)

Needs Docker with Compose.

    cp .env.example .env
    docker compose up --build

The API is on http://localhost:8081, health on http://localhost:8081/actuator/health.
Swagger UI is on http://localhost:8081/swagger-ui.html and the raw document on
http://localhost:8081/v3/api-docs.
The mock billers run on ports 9081 (AquaCo), 9082 (ElectroCo) and 9083 (TopUpNet).

## Modules

Each module owns its data and talks to the others through a port, never through a class from
another module's internals. `ModuleBoundaryTest` enforces the rule: a new cross-module import
fails the build until the edge is recorded in `docs/design/architecture/architecture.md`
section 4.4.

| Module | Owns |
|---|---|
| accounts | registration, verification, blocking, wallets, ledger, refunds |
| catalog | billers, services, required input fields |
| billers | the three biller adapters (ElectroCo, AquaCo, TopUpNet) and the callback |
| fees | fee rules, promotions, agent commission |
| fraud | blocked accounts, single and daily limits, velocity |
| payments | the payment state machine, holds, idempotency, the UNKNOWN retry job |
| notifications | observers on payment events, SMS and push senders with retry |
| reconciliation | the settlement report and the UNKNOWN resolution port |
| shared | money, ids, events, the OpenAPI description |

## API

Full endpoint reference and examples: [docs/api.md](docs/api.md).

The API is versioned under `/api/v1` except the payments endpoints, which are still under
`/api/payments`. That is a known inconsistency, recorded here rather than quietly renamed,
because the smoke test and the demo script depend on the current path.

Admin endpoints take the acting account id in the `X-Actor` header. There is no authentication
yet: the header is trusted, which is the largest known gap in the project.

## Payment life cycle

Eight states and nine transitions (`docs/design/puml-designs/payment-state.puml`):
INITIATED, FUNDS_HELD, SENT_TO_BILLER, COMPLETED, FAILED, UNKNOWN, REJECTED, REFUNDED.

A biller that never answers leaves the payment in UNKNOWN, never FAILED, because the money may
already have moved. `UnknownPaymentRetryJob` asks the biller again one, five and fifteen minutes
after the payment became UNKNOWN; a biller that cannot read a payment back is not guessed at, and
the payment stays for reconciliation.

## Design patterns

One note per pattern, each with the problem, the code before, the AI prompt used, a critique of
the first answer and the final code:

| Pattern | Where | Note |
|---|---|---|
| State | payment transitions | [docs/patterns/state.md](docs/patterns/state.md) |
| Strategy | fee calculation | [docs/patterns/strategy-fees.md](docs/patterns/strategy-fees.md) |
| Chain of Responsibility | fraud checks | [docs/patterns/chain-fraud.md](docs/patterns/chain-fraud.md) |
| Adapter and Factory | biller integrations | [docs/patterns/adapter-factory-billers.md](docs/patterns/adapter-factory-billers.md) |
| Observer | notifications | [docs/patterns/observer-notifications.md](docs/patterns/observer-notifications.md) |
| Command | UNKNOWN payment retry | [docs/patterns/command.md](docs/patterns/command.md) |

## Tests

    ./mvnw verify

Runs the unit and integration tests, Checkstyle and the JaCoCo coverage check. The configured
JaCoCo minimum is **70% line coverage** (`jacoco.minimum=0.70` in `pom.xml`). A local
verification recorded in the Phase 2 evidence on 2026-12-18 reported 77.87% line coverage
(1,974 covered / 2,535 total lines) and 325 tests across 67 suites, with no failures, errors or
skips. Treat that percentage and test count as the dated local measurement, not a guarantee for
every later commit; use the current CI artifact and summary for the exact revision being assessed.

The CI workflow runs `./mvnw -B clean verify` and uploads Surefire and JaCoCo reports. Checkstyle
completed successfully in the recorded verification, although the Maven log contained style
warnings; a passing build should not be described as warning-free.

## Pipeline

On every push: build, lint (Checkstyle with `google_checks.xml`), all tests, coverage report,
image build, and an end-to-end job that starts Postgres, the three mock billers and the app, seeds
demo data, posts one payment and checks the answer.

On main: the deploy job is configured to use a self-hosted runner only when
`vars.DEPLOY_ENABLED == 'true'`. The repository contains health-check and rollback scripts;
a skipped job does not prove that a deployment or rollback ran successfully.

## Roll back

Every deploy saves the running image as `paylink-app:previous`. To go back:

    bash scripts/rollback.sh

## Known gaps

- No authentication yet. The `X-Actor` header is trusted, and catalog admin endpoints do not
  consistently enforce the ADMIN role. This is the largest security gap and the system is not
  suitable for real-money production.
- The payments endpoints are not under `/api/v1` like the rest of the API.
- The modular boundaries have documented read-only SQL exceptions and remaining violations;
  see `docs/design/architecture/architecture.md` section 4.4.
- RabbitMQ topology and consumers are part of the Phase 2 stack. Verify event publication and
  consumer handling with the dedicated end-to-end evidence; queue existence alone is not proof
  of successful event processing.
- The deployment job is conditional on `vars.DEPLOY_ENABLED == 'true'` and a working self-hosted
  runner. A skipped deployment job is not evidence of a successful deployment or rollback.

## Documentation

- `docs/requirements.md` and `docs/Requirements.pdf`: user stories and acceptance criteria.
- `docs/design/`: architecture, ADRs, glossary, stack decision, PlantUML sources and images.
- `docs/patterns/`: the six pattern notes.
- `docs/api.md`: the endpoint reference.
- `docs/prompt-log.md`: AI prompts, including incorrect answers and corrections.
- `docs/team-contribution-audit.md`: final agreed roles cross-checked against representative GitHub commits and PRs.
- `docs/CONTRIBUTING.md`: the branch, PR and review rules.

## Demo

Final project demo: [PayLink Demo — Google Drive](https://drive.google.com/drive/folders/1qSJE81PbA4iqpZ9Pe1HpS_1b3hZx69e0?usp=sharing).

## Team

| Person | Official role | Primary responsibility |
|---|---|---|
| 1 — Alaa Khalaf AbdElmotamed | Wallet & Product Lead | accounts/wallet, ledger, holds, top-ups, fees, promotions, commission, fraud, catalog, audit, requirements and product/demo scenarios |
| 2 — Abdelrahman Ahmed Ashry | Payments & Quality / DevOps Lead | payment state machine/orchestration, idempotency, UNKNOWN/retries/refunds, CI, coverage, Docker image pipeline, deployment/rollback, performance testing and API/README rules |
| 3 — Shaza Mosad Abdelrahman | Billers & Infra Lead | ElectroCo/AquaCo/TopUpNet adapters and mocks, callbacks, timeouts, settlement parsing, Docker/Compose infrastructure, biller hard cases and deployment comparison |
| 4 — Mariam Mohamed Ali | Architecture & Events Lead | architecture/ADRs/module boundaries, notifications, RabbitMQ/event consumers, reconciliation and settlement difference reports, diagrams and data ownership |

The official roles above are the team's final agreed distribution. For the evidence-backed history of who authored the implementation commits and PRs, see [docs/team-contribution-audit.md](docs/team-contribution-audit.md). GitHub merge commits are not treated as the original implementation author.
