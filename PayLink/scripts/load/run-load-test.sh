#!/usr/bin/env bash
# Loads the load-test customers, then runs the NFR-02 load test against the running stack.
# Usage: bash scripts/load/run-load-test.sh [baseUrl] [rps] [seconds] [accounts]
set -eu
cd "$(dirname "$0")/../.."

docker compose exec -T postgres \
  psql -v ON_ERROR_STOP=1 -U "${POSTGRES_USER:-paylink_user}" -d "${POSTGRES_DB:-paylink}" \
  < scripts/load/load-seed.sql

java scripts/load/PaymentLoadTest.java \
  "${1:-http://localhost:8081}" "${2:-100}" "${3:-60}" "${4:-200}"
