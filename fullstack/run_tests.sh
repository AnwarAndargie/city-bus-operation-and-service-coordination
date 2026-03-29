#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
UNIT_DIR="${ROOT_DIR}/unit_tests"
API_DIR="${ROOT_DIR}/API_tests"
FRONTEND_DIR="${ROOT_DIR}/frontend"
UNIT_SUMMARY_FILE="${UNIT_DIR}/.summary"
API_SUMMARY_FILE="${API_DIR}/.summary"

TOTAL=0
PASSED=0
FAILED=0
ERROR_LOG_FILE="${ROOT_DIR}/test-error.log"
: > "${ERROR_LOG_FILE}"

run_case() {
  local name="$1"
  local command="$2"
  local summary_file="$3"
  echo "[RUN] ${name}"
  if bash -lc "${command}" >>"${ERROR_LOG_FILE}" 2>&1; then
    echo "[PASS] ${name}"
  else
    echo "[FAIL] ${name}"
    echo "[ERROR LOG] See ${ERROR_LOG_FILE}"
  fi
  if [[ -f "${summary_file}" ]]; then
    # shellcheck disable=SC1090
    source "${summary_file}"
    TOTAL=$((TOTAL + TOTAL_CASES))
    PASSED=$((PASSED + PASSED_CASES))
    FAILED=$((FAILED + FAILED_CASES))
  else
    FAILED=$((FAILED + 1))
  fi
  echo
}

run_frontend_case() {
  local log_file="/tmp/busnexus-frontend-tests.log"
  echo "[RUN] Frontend tests"

  set +e
  docker run --rm \
    -v "${FRONTEND_DIR}:/app" \
    -v "${HOME}/.npm:/root/.npm" \
    -w /app \
    node:22-alpine \
    sh -lc "npm ci && npm run build && npm test" >"${log_file}" 2>&1
  local frontend_exit=$?
  set -e

  cat "${log_file}" >>"${ERROR_LOG_FILE}"

  if [[ ${frontend_exit} -eq 0 ]]; then
    echo "[PASS] Frontend tests"
  else
    echo "[FAIL] Frontend tests"
    echo "[ERROR LOG] See ${ERROR_LOG_FILE}"
  fi

  local frontend_total
  local frontend_failed
  local frontend_passed
  frontend_total=$(grep -E '^# tests ' "${log_file}" | tail -n 1 | awk '{print $3}')
  frontend_failed=$(grep -E '^# fail ' "${log_file}" | tail -n 1 | awk '{print $3}')
  frontend_passed=$(grep -E '^# pass ' "${log_file}" | tail -n 1 | awk '{print $3}')

  if [[ -z "${frontend_total}" ]]; then
    frontend_total=1
    if [[ ${frontend_exit} -eq 0 ]]; then
      frontend_passed=1
      frontend_failed=0
    else
      frontend_passed=0
      frontend_failed=1
    fi
  fi

  frontend_failed=${frontend_failed:-0}
  frontend_passed=${frontend_passed:-0}

  TOTAL=$((TOTAL + frontend_total))
  PASSED=$((PASSED + frontend_passed))
  FAILED=$((FAILED + frontend_failed))
  echo
}

echo "===== BusNexus Test Runner ====="

run_case "Unit tests" "bash '${UNIT_DIR}/run_unit_tests.sh'" "${UNIT_SUMMARY_FILE}"
run_case "API functional tests" "bash '${API_DIR}/run_api_tests.sh'" "${API_SUMMARY_FILE}"
run_frontend_case

echo "===== Test Summary ====="
echo "Total: ${TOTAL}"
echo "Passed: ${PASSED}"
echo "Failed: ${FAILED}"

if [[ ${FAILED} -gt 0 ]]; then
  echo "Result: FAILED"
  exit 1
fi

echo "Result: PASSED"
