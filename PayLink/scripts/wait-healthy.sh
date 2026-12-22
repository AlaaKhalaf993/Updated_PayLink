#!/usr/bin/env bash
# Waits until the app answers /actuator/health with UP. Exit 1 on timeout.
URL="${1:-http://localhost:8081/actuator/health}"
TRIES="${2:-40}"

for i in $(seq 1 "$TRIES"); do
  if curl -fsS "$URL" 2>/dev/null | grep -q '"status":"UP"'; then
    echo "Healthy after attempt $i"
    exit 0
  fi
  echo "Waiting for the app ($i/$TRIES)..."
  sleep 5
done
echo "App did not become healthy" >&2
exit 1