#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

if ! command -v java >/dev/null 2>&1; then
  echo "Java is not installed. Install Java 21 and try again." >&2
  exit 1
fi
if ! command -v mvn >/dev/null 2>&1; then
  echo "Maven is not installed or not on PATH. Install Maven 3.9+ and try again." >&2
  exit 1
fi

JAVA_MAJOR="$(java -version 2>&1 | awk -F '[".]' '/version/ {print $2; exit}' || true)"
if [[ "${JAVA_MAJOR}" =~ ^[0-9]+$ ]] && (( JAVA_MAJOR < 21 )); then
  echo "Java 21 or newer is required. Detected Java ${JAVA_MAJOR}." >&2
  exit 1
fi

# Load local settings from .env if present (KEY=value lines, shell syntax).
if [[ -f .env ]]; then
  echo "Loading settings from .env"
  set -a
  # shellcheck disable=SC1091
  source ./.env
  set +a
fi

if [[ -z "${OPENAQ_API_KEY:-}" ]]; then
  echo "Note: OPENAQ_API_KEY is not set. Live OpenAQ mode will show an error; Synthetic demo still works."
fi

echo "Starting ClearPlay India on port ${SERVER_PORT:-8081}..."
exec mvn -q spring-boot:run
