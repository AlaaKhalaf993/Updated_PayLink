# Final submission evidence

All screenshots below were captured on 19 December 2026 from the running Docker Compose stack and from GitHub Actions.

## Test evidence

| Evidence | Verified result |
|---|---|
| Maven clean verify | `BUILD SUCCESS`; 328 tests; 0 failures, 0 errors, 0 skipped; 0 Checkstyle violations. |
| JaCoCo | 75% instruction coverage, 65% branch coverage and approximately 77.8% line coverage. The configured minimum is 70% line coverage at bundle level; the gate passed. |
| NFR-02 load test | 6,000/6,000 COMPLETED; 100 payments/sec for 60.01 seconds; 0 technical errors; p50 85 ms, p95 4,165 ms, p99 4,899 ms. |

## Maven clean verify

Automated test results: 328 tests run, 0 failures, 0 errors, 0 skipped.

![Automated test results](maven-tests-results.jpeg)

Checkstyle with 0 violations, JaCoCo coverage checks met, BUILD SUCCESS.

![Maven verify BUILD SUCCESS](maven-verify-success.jpeg)

## JaCoCo coverage

JaCoCo HTML summary, total 75% instructions and 65% branches.

![JaCoCo coverage summary](jacoco-coverage.jpeg)

The same totals as a machine-readable graphic:

![JaCoCo coverage summary graphic](jacoco-coverage-summary.svg)

## Continuous integration and performance

GitHub Actions run of `load.yml` with the NFR-02 job summary.

![NFR-02 load test](actions-load-test.jpeg)

## Runtime evidence

Application health endpoint reporting `UP`.

![Actuator health](actuator-health.jpeg)

Docker Compose services and their health status.

![Docker Compose services](docker-compose-ps.jpeg)

Containers running in Docker Desktop with application logs.

![Docker Desktop](docker-desktop.jpeg)

## API evidence

Swagger UI listing the documented endpoints.

![Swagger UI](swagger-api.jpeg)

`POST /api/payments` request with the idempotency key and request body.

![Payment request](swagger-payment-request.jpeg)

`POST /api/payments` successful response.

![Payment success](swagger-payment-success.jpeg)

## Linked execution evidence

- [NFR-02 workflow and run history](../../actions/workflows/load.yml)
- [PayLink CI run #435](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410919066), 328 tests, JaCoCo gate, Docker build and strengthened smoke test passed.
- [End-to-end payment run #101](https://github.com/AlaaKhalaf993/PayLink/actions/runs/50410919051), payment and ledger verification passed.
