#!/usr/bin/env sh
set -eu

cd "$(dirname "$0")"

if ! command -v java >/dev/null 2>&1; then
  echo "Java is not installed or is not available on PATH."
  echo "Use ./run-demo-docker.sh to run the demo without local Java/Gradle."
  exit 1
fi

JAVA_VERSION="$(java -version 2>&1 | awk -F '"' '/version/ { print $2; exit }')"
JAVA_MAJOR="$(printf '%s\n' "${JAVA_VERSION}" | awk -F. '{ if ($1 == "1") print $2; else print $1 }')"
if [ -n "${JAVA_MAJOR}" ] && [ "${JAVA_MAJOR}" -lt 17 ]; then
  echo "Java ${JAVA_VERSION} is too old. The demo requires Java 17 or newer."
  echo "Use ./run-demo-docker.sh to run the demo without changing local Java."
  exit 1
fi

DEMO_PORT="${DEMO_PORT:-8080}"

echo "Starting fitness-sync demo on http://localhost:${DEMO_PORT}"
echo "Use DEMO_PORT=8081 ./run-demo.sh if port 8080 is already busy."

exec ./gradlew --no-daemon --console=plain :sync-demo-app:run -PdemoPort="${DEMO_PORT}"
