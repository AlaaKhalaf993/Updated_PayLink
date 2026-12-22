#!/usr/bin/env bash
# Deploys the whole stack. Keeps the running image as paylink-app:previous for rollback.
set -u
cd "$(dirname "$0")/.."

[ -f .env ] || cp .env.example .env

if docker image inspect paylink-app:latest >/dev/null 2>&1; then
  docker tag paylink-app:latest paylink-app:previous
  echo "Saved the current image as paylink-app:previous"
fi

docker compose up -d --build || exit 1

if bash scripts/wait-healthy.sh; then
  echo "Deploy OK"
else
  echo "Deploy failed, rolling back" >&2
  docker compose logs --tail 80 app
  bash scripts/rollback.sh
  exit 1
fi