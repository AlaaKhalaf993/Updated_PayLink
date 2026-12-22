# Team contribution audit — official roles vs GitHub history

**Repository reviewed:** `AlaaKhalaf993/PayLink`  
**History snapshot:** main and merged PR history through 2026-12-19.  
**Interpretation:** the team role assignment below is the agreed responsibility baseline. The GitHub evidence lists representative implementation commits authored under each member's GitHub identity. Merge commits are not used as proof of implementation authorship when the feature commit identifies a different author.

## Official team mapping

| Person | Official name | GitHub identity used in commit history | Final agreed role |
|---|---|---|---|
| 1 | Alaa Khalaf AbdElmotamed | `AlaaKhalaf993` | Wallet & Product Lead |
| 2 | Abdelrahman Ahmed Ashry | `Abdelrahman-Ashry` / `Abdelrahman` | Payments & Quality / DevOps Lead |
| 3 | Shaza Mosad Abdelrahman | `shaza-morad` | Billers & Infra Lead |
| 4 | Mariam Mohamed Ali | `Mariam-Mohamedali` / `Mariam` | Architecture & Events Lead |

## Person 1 — Wallet & Product Lead

**Agreed scope:** accounts/wallet, ledger, holds, top-ups, fees, promotions, agent commission, fraud, catalog, audit log, product requirements and demo scenarios.

**Representative GitHub evidence authored as `AlaaKhalaf993`:**

- PR #57 / `2c574e73` — ledger-backed wallet operations.
- PR #59 / `5c855b1f` — fee strategies and promotions.
- PR #60 / `f8f146dc` — fraud rules chain.
- PR #63 / `77117480` — catalog validation and status updates.
- PR #79 / `236c139b` — final Person 1 wallet/fraud scope.
- PR #82 / `ff7c45bf` — agent attribution in payment processing.
- PR #41 / `6172eb26` — shared audit/catalog foundation.

**Documentation trail:** final report and delivery evidence updates include commits `bfbc39d0`, `a2598c5e`, `8d56acd2`, and the official-role report branch.

## Person 2 — Payments & Quality / DevOps Lead

**Agreed scope:** payment state machine and transitions, orchestration, idempotency, refund requests, UNKNOWN retries/Command, payment hard cases, GitHub Actions, JaCoCo, image build, deployment health/rollback, NFR-02 load test, README/API documentation.

**Representative GitHub evidence authored as `Abdelrahman-Ashry`:**

- PR #16 / `6e035e24` — payment state machine.
- PR #40 / `50033b78` — payment idempotency.
- PR #44 / `e118aa56` and PR #45 / `bd0e2be3` — payment orchestration and API.
- PR #55 / `53fb79c1` — deploy, health check and rollback pipeline.
- PR #64 / `73379df2` — JaCoCo coverage gate.
- PR #68 / `189f530f` — orchestration refactor.
- PR #76 / `7323fedf` and PR #77 / `3a91fa37` — UNKNOWN retry behavior and related work.
- Commit `a95bad89` — NFR-02 load-test generator, seed and on-demand workflow.
- Commit `3a68eee` — prompt-log entry documenting the load-test work.
- Commit `9e6b863a` — README rewrite and API reference.

## Person 3 — Billers & Infra Lead

**Agreed scope:** Flyway V1/ER alignment, shared Money and initial package/infrastructure setup, Dockerfiles/Compose, ElectroCo/AquaCo/TopUpNet adapters and mocks, callbacks, timeouts, settlement parsing, biller hard cases, Adapter/Factory note and deployment comparison.

**Representative GitHub evidence authored as `shaza-morad`:**

- PR #7 / `7d6649b2` — initial biller catalog foundation (later catalog ownership is Person 1 in the final agreed distribution).
- PR #17 / `6dc10ed6` — Flyway V1 schema.
- PR #26 / `bd9b4991` — AquaCo adapter.
- PR #32 / `e2d6006d` — ElectroCo adapter.
- PR #33 / `05bfa029` — ElectroCo v2 change request.
- PR #35 / `5ddd52f0` — TopUpNet adapter/callback.
- PR #36 / `2d55b15b` — mock biller services and Compose wiring.
- PR #39 / `d9c46f90` — biller adapter wiring.
- PR #46 / `4b2ce958` — biller hard cases.
- PR #87 / `b40671b7` — AWS deployment cost estimate.
- PR #88 / `f493e64d` and PRs #95–#98 — biller TDD and HC-2 delay evidence.

## Person 4 — Architecture & Events Lead

**Agreed scope:** architecture style and module boundaries, ADRs, diagrams, notifications (SMS/email/push, templates and retries), RabbitMQ/event integration, reconciliation and settlement-difference reports, data ownership and quality-attribute analysis.

**Representative GitHub evidence authored as `Mariam-Mohamedali`:**

- PR #12 / `03dbbe99` — notifications foundation.
- PR #21 / `41b4038c` — notification persistence.
- PR #25 / `300d37c7` — notification sender factory.
- PR #28 / `617afd85` and PR #30 / `fe908114` — retry handling and payment-event observer.
- PR #34 / `a9477687` and PR #37 / `636e785e` — reconciliation entities, service and reports.
- PR #51 / `245895f3` — ADRs, class diagram and Phase 2 prompt log.
- PR #69 / `eb79db6e` — broker topology and message shapes.
- Commit `08e78902` — RabbitMQ topology and payment/settlement consumers.
- Commit `126e324b` — fees payment-event queue and consumer.
- Commit `dfde9984` — reconciliation endpoints, broker publisher and real contacts port.
- Commit `ebeafb8e` — end-to-end event-path smoke-test proof.
- PR #91 / `0f17656c` — ownership and ADR status alignment.

## Shared work and attribution caveats

- Person 1's final agreed role includes final-report assembly and demo scenario preparation; the final report and demo recording/sign-off are still team deliverables.
- Some changes were merged by another member. For example, a PR merge commit authored by the person who clicked Merge does not make that person the author of the feature; this audit points to the underlying feature commit/PR head.
- Later integration fixes can cross ownership boundaries. Examples include Person 1's agent-attribution change (PR #82), the RabbitMQ JSON/smoke correction authored by Person 1 in PR #99, and the PR #101 performance corrective code authored by Person 1 even though NFR-02 load-test ownership and test workflow belong to Person 2. PR #101 was merged as main commit `8475dfa7`; its CI passed on retry, but a fresh NFR-02 measurement remains outstanding. These are recorded as cross-module contributions, not used to rewrite the agreed module owners.
- Catalog's initial foundation appears in Shaza's early PR #7, but the **final agreed ownership** in the supplied role sheet is Person 1. The ownership table and README therefore follow the final role sheet, while this audit preserves the historical commit fact.
- The GitHub history proves the author identity attached to commits; it cannot independently prove the amount of work done outside GitHub, who reviewed every line, or the team's private verbal agreement. The official role mapping comes from the team's confirmed final assignment, not from commit volume.
