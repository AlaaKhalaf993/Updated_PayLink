#!/usr/bin/env bash
# Loads the demo customer and wallet into the running stack.
set -eu
cd "$(dirname "$0")/.."

docker compose exec -T postgres \
  psql -v ON_ERROR_STOP=1 -U "${POSTGRES_USER:-paylink_user}" -d "${POSTGRES_DB:-paylink}" \
  < scripts/demo-seed.sql
echo "Demo data loaded: customer 00000000-0000-0000-0000-0000000000d1 with 2000.00 EGP"