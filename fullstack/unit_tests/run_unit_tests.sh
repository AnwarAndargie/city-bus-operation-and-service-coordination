#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND_DIR="${ROOT_DIR}/backend"
SUMMARY_FILE="${ROOT_DIR}/unit_tests/.summary"
REPORT_DIR="${BACKEND_DIR}/target/surefire-reports"

rm -f "${SUMMARY_FILE}"
docker run --rm -v "${BACKEND_DIR}:/app" -w /app maven:3.9.9-eclipse-temurin-21 rm -rf target >/dev/null 2>&1 || true

echo "[unit_tests] Running backend unit tests in Maven container"

set +e
docker run --rm \
  -v "${BACKEND_DIR}:/app" \
  -v "${HOME}/.m2:/root/.m2" \
  -w /app \
  maven:3.9.9-eclipse-temurin-21 \
  ./mvnw test >/tmp/busnexus-unit-tests.log 2>&1
MVN_EXIT=$?
set -e

docker run --rm -v "${BACKEND_DIR}:/app" -w /app maven:3.9.9-eclipse-temurin-21 chown -R "$(id -u):$(id -g)" target >/dev/null 2>&1 || true

if [[ ! -d "${REPORT_DIR}" ]]; then
  cat /tmp/busnexus-unit-tests.log
  exit 1
fi

TOTAL_CASES=$(( $( (grep -h -o '<testcase ' "${REPORT_DIR}"/TEST-*.xml || true) | wc -l | tr -d ' ' ) ))
FAILED_CASES=$(( $( (grep -h -E -o '<failure[ >]|<error[ >]|<skipped[ >]' "${REPORT_DIR}"/TEST-*.xml || true) | wc -l | tr -d ' ' ) ))
PASSED_CASES=$((TOTAL_CASES - FAILED_CASES))

cat /tmp/busnexus-unit-tests.log

echo "TOTAL_CASES=${TOTAL_CASES}" > "${SUMMARY_FILE}"
echo "PASSED_CASES=${PASSED_CASES}" >> "${SUMMARY_FILE}"
echo "FAILED_CASES=${FAILED_CASES}" >> "${SUMMARY_FILE}"

if [[ ${MVN_EXIT} -ne 0 ]]; then
  echo "[unit_tests] Maven execution failed"
  exit 1
fi

echo "[unit_tests] Maven execution succeeded"
