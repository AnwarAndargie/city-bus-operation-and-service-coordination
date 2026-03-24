#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"

echo "[tests/api] Running bootstrap API checks against ${BASE_URL}"

if ! command -v curl >/dev/null 2>&1; then
  echo "[tests/api] curl is required"
  exit 1
fi

HEALTH_STATUS="$(curl -s -o /dev/null -w "%{http_code}" "${BASE_URL}/actuator/health" || true)"
if [[ "${HEALTH_STATUS}" != "200" ]]; then
  echo "[tests/api] Health check failed: HTTP ${HEALTH_STATUS}"
  exit 1
fi

SYSTEM_STATUS="$(curl -s -o /dev/null -w "%{http_code}" "${BASE_URL}/api/v1/system/status" || true)"
if [[ "${SYSTEM_STATUS}" != "200" ]]; then
  echo "[tests/api] System status API failed: HTTP ${SYSTEM_STATUS}"
  exit 1
fi

echo "[tests/api] API checks passed"
