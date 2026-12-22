# PayLink Phase 2 — final delivery checklist

**Snapshot reviewed:** 2026-12-19  
**Repository:** `AlaaKhalaf993/PayLink`  
**Role baseline:** final team distribution in `docs/final-report-draft.md`; commit attribution in `docs/team-contribution-audit.md`.

This checklist separates repository/CI evidence from performance acceptance and actions that require the team's local environment or approval.

## Verified repository and CI evidence

- [x] Six documented patterns exist in `docs/patterns/`: State, Strategy, Chain of Responsibility, Adapter/Factory, Observer and Command.
- [x] Biller adapter TDD evidence is merged (PR #88); the ElectroCo 12-second payment/hold hard case is merged (PRs #95–#98).
- [x] HC-2 test proves that a real 12-second ElectroCo response exceeds the production 10-second timeout, leaves the payment UNKNOWN and preserves the hold.
- [x] RabbitMQ business-effect smoke test passed on PR #99: CI run #435 asserted a COMPLETED payment and one persisted notification, with the SMS sender handling the event. This is stronger evidence than queue existence alone.
- [x] Latest final-report branch verification: CI push #490 and PR #491 passed build/test, Docker image build and Compose smoke test; PR #491 recorded 328 tests, 0 failures/errors/skips, 0 Checkstyle violations and JaCoCo gate passed. End-to-end payment #123 passed inquiry, payment and ledger verification. Deploy was skipped.
- [x] PR #101 performance correction was merged into `main` as `8475dfa7`; CI run #441 passed on retry/attempt 2 on 2026-12-19. The later Dockerfile fix on this report branch also passed image build and smoke test in CI #490/#491. These runs validate build/tests/image/smoke, not the NFR-02 load target.
- [x] Historical local verification recorded 325 tests / 67 suites, 0 failures/errors/skips and 77.87% line coverage; configured JaCoCo minimum is 70%. The newer CI evidence on PR #99 recorded 328 tests, 0 failures/errors/skips, Checkstyle 0 violations and JaCoCo gate passed. Use the exact workflow artifact for any final percentage claim.

## Still open — required before final submission

### 1. NFR-02 performance acceptance
- [ ] Run `.github/workflows/load.yml` against merged `main` commit `8475dfa7` (or the latest merged performance-fix commit): 100 payments/sec for 60 seconds, 200 accounts.
- [ ] Save the workflow URL and raw artifact; record sent/completed counts, throughput and p50/p95/p99 in `docs/performance.md`.
- [ ] Do not mark NFR-02 PASS unless at least 5,700 of 6,000 payments complete and throughput meets the workflow's acceptance threshold.

### 2. Deployment and rollback evidence
- [ ] Confirm the team's self-hosted runner and deployment host are online.
- [ ] Only then set `DEPLOY_ENABLED=true` and run the main deployment workflow.
- [ ] Save health-check evidence and perform rollback only in a safe demo environment.
- [ ] State clearly that image rollback does not reverse Flyway/database migrations. A skipped deploy job is not deployment evidence.

### 3. Cloud cost estimate
- [ ] Treat the AWS figures in `docs/deployment-comparison.md` as an illustrative estimate, not a quote.
- [ ] Recalculate in AWS Pricing Calculator for the chosen region, task count, storage, data transfer, backup retention and availability-zone design before presenting a final operational budget.

### 4. Final packaging and team approval
- [ ] Generate and review the final PDF against the course page limit and rubric.
- [ ] Record the required demo (successful payment, failed/refunded or UNKNOWN case, and CI/deployment evidence).
- [ ] Upload and review the final recording in the [PayLink Demo Google Drive folder](https://drive.google.com/drive/folders/1qSJE81PbA4iqpZ9Pe1HpS_1b3hZx69e0?usp=sharing).
- [ ] Obtain team approval of the role/contribution record and report.
- [ ] Create/push the final tag only after the load test, deployment decision, PDF and demo are signed off.

## Known limitations to disclose

- Authentication/authorization is incomplete: `X-Actor` is trusted and catalog admin authorization is not consistently enforced. The system is not production-ready for real money.
- Payment routes are not consistently versioned under `/api/v1`.
- Module-boundary violations and read-only cross-module SQL exceptions remain documented in the architecture report.
- NFR-02 has not passed; the historical measurements are 16.4–16.5 payments/sec with zero COMPLETED payments.
- Deployment/rollback on the team's actual self-hosted environment has not been evidenced in the inspected GitHub runs.

## Evidence links

- [Repository](https://github.com/AlaaKhalaf993/PayLink)
- [PR #99 — RabbitMQ JSON/smoke fix](https://github.com/AlaaKhalaf993/PayLink/pull/99)
- [PR #100 — final report and roles](https://github.com/AlaaKhalaf993/PayLink/pull/100)
- [PR #101 — performance correction](https://github.com/AlaaKhalaf993/PayLink/pull/101)
- [CI run #441](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50411326005)
- [PR #100 CI run #447](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50412063769)
- [PR #100 end-to-end run #107](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50412063847)
- [NFR-02 workflow](https://github.com/AlaaKhalaf993/PayLink/actions/workflows/load.yml)
- [Latest PayLink CI PR run #491](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473194775)
- [Latest end-to-end payment run #123](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50473194782)
