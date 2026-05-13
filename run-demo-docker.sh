#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")"

if ! command -v docker >/dev/null 2>&1; then
  echo "Docker is not installed or is not available on PATH."
  echo "Install Docker Desktop, or run ./run-demo.sh with Java 17+ installed."
  exit 1
fi

DEMO_PORT="${DEMO_PORT:-8080}"

echo "Starting fitness-sync demo in Docker on http://localhost:${DEMO_PORT}"
echo "Use DEMO_PORT=8081 ./run-demo-docker.sh if port 8080 is already busy."

if docker compose version >/dev/null 2>&1; then
  DEMO_PORT="${DEMO_PORT}" docker compose up --build sync-demo-app
else
  docker build -f sync-demo-app/Dockerfile -t fitness-sync-demo .
  docker run --rm -p "${DEMO_PORT}:8080" fitness-sync-demo
fi
