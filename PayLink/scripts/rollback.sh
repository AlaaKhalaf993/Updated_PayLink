#!/usr/bin/env bash
# Goes back to the image saved before the last deploy.
set -u
cd "$(dirname "$0")/.."

if ! docker image inspect paylink-app:previous >/dev/null 2>&1; then
  echo "No previous image to roll back to" >&2
  exit 1
fi

docker tag paylink-app:previous paylink-app:latest
docker compose up -d --no-build app
bash scripts/wait-healthy.sh && echo "Rolled back to the previous version"