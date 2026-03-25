#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
UNIT_DIR="${ROOT_DIR}/unit_tests"
API_DIR="${ROOT_DIR}/API_tests"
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

echo "===== BusNexus Test Runner ====="

run_case "Unit tests" "bash '${UNIT_DIR}/run_unit_tests.sh'" "${UNIT_SUMMARY_FILE}"
run_case "API functional tests" "bash '${API_DIR}/run_api_tests.sh'" "${API_SUMMARY_FILE}"

echo "===== Test Summary ====="
echo "Total: ${TOTAL}"
echo "Passed: ${PASSED}"
echo "Failed: ${FAILED}"

if [[ ${FAILED} -gt 0 ]]; then
  echo "Result: FAILED"
  exit 1
fi

echo "Result: PASSED"
