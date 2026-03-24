#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND_DIR="${ROOT_DIR}/backend"
UNIT_DIR="${ROOT_DIR}/tests/unit"
API_DIR="${ROOT_DIR}/tests/api"

TOTAL=0
PASSED=0
FAILED=0

run_case() {
  local name="$1"
  local command="$2"
  TOTAL=$((TOTAL + 1))
  echo "[RUN] ${name}"
  if bash -lc "${command}"; then
    PASSED=$((PASSED + 1))
    echo "[PASS] ${name}"
  else
    FAILED=$((FAILED + 1))
    echo "[FAIL] ${name}"
  fi
  echo
}

echo "===== BusNexus Test Runner ====="

run_case "Backend unit tests" "cd '${BACKEND_DIR}' && ./mvnw -q test"
run_case "Tests / Unit" "bash '${UNIT_DIR}/run_unit_tests.sh'"
run_case "Tests / API" "bash '${API_DIR}/run_api_tests.sh'"

echo "===== Test Summary ====="
echo "Total: ${TOTAL}"
echo "Passed: ${PASSED}"
echo "Failed: ${FAILED}"

if [[ ${FAILED} -gt 0 ]]; then
  echo "Result: FAILED"
  exit 1
fi

echo "Result: PASSED"
