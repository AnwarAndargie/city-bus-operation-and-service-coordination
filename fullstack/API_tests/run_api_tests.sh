#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SUMMARY_FILE="${ROOT_DIR}/API_tests/.summary"
BACKEND_DIR="${ROOT_DIR}/backend"
REPORT_DIR="${BACKEND_DIR}/target/failsafe-reports"

rm -f "${SUMMARY_FILE}"
docker run --rm -v "${BACKEND_DIR}:/app" -w /app maven:3.9.9-eclipse-temurin-21 rm -rf target >/dev/null 2>&1 || true

echo "[API_tests] Running Spring Boot API integration tests"

docker compose -f "${ROOT_DIR}/docker-compose.yml" down -v >/dev/null 2>&1 || true
docker compose -f "${ROOT_DIR}/docker-compose.yml" up -d --build postgres rabbitmq backend >/dev/null

for _ in {1..60}; do
  if curl -fsS "http://localhost:8080/actuator/health" >/dev/null 2>&1; then
    break
  fi
  sleep 2
done

set +e
docker run --rm \
  -v "${BACKEND_DIR}:/app" \
  -v "${HOME}/.m2:/root/.m2" \
  --add-host=host.docker.internal:host-gateway \
  -w /app \
  maven:3.9.9-eclipse-temurin-21 \
  ./mvnw verify -DskipUnitTests=true -Dapi.base-url=http://host.docker.internal:8080 >/tmp/busnexus-api-tests.log 2>&1
MVN_EXIT=$?
set -e

docker run --rm -v "${BACKEND_DIR}:/app" -w /app maven:3.9.9-eclipse-temurin-21 chown -R "$(id -u):$(id -g)" target >/dev/null 2>&1 || true
docker compose -f "${ROOT_DIR}/docker-compose.yml" down -v >/dev/null 2>&1 || true

if [[ ! -d "${REPORT_DIR}" ]]; then
  cat /tmp/busnexus-api-tests.log
  exit 1
fi

TOTAL_CASES=$(( $( (grep -h -o '<testcase ' "${REPORT_DIR}"/TEST-*.xml || true) | wc -l | tr -d ' ' ) ))
FAILED_CASES=$(( $( (grep -h -E -o '<failure[ >]|<error[ >]|<skipped[ >]' "${REPORT_DIR}"/TEST-*.xml || true) | wc -l | tr -d ' ' ) ))
PASSED_CASES=$((TOTAL_CASES - FAILED_CASES))

cat /tmp/busnexus-api-tests.log

echo "TOTAL_CASES=${TOTAL_CASES}" > "${SUMMARY_FILE}"
echo "PASSED_CASES=${PASSED_CASES}" >> "${SUMMARY_FILE}"
echo "FAILED_CASES=${FAILED_CASES}" >> "${SUMMARY_FILE}"

if [[ ${MVN_EXIT} -ne 0 ]]; then
  echo "[API_tests] Maven execution failed"
  exit 1
fi

echo "[API_tests] Maven execution succeeded"
