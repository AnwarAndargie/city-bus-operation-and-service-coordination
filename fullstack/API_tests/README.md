# API Integration Tests

This directory contains the Dockerized backend API integration test runner for BusNexus.

## Script

- `run_api_tests.sh`: runs backend integration tests (`./mvnw verify -DskipUnitTests=true`) against a live Dockerized backend stack.

## How It Works

1. Removes stale backend `target/` artifacts.
2. Starts `postgres`, `rabbitmq`, and `backend` with Docker Compose.
3. Waits for backend health on `http://localhost:8080/actuator/health`.
4. Runs integration tests in a Maven container with `api.base-url=http://host.docker.internal:8080`.
5. Collects Failsafe XML reports from `backend/target/failsafe-reports/`.
6. Writes case counts to `API_tests/.summary` for aggregation by `fullstack/run_tests.sh`.
7. Stops and removes stack containers and volumes (`docker compose down -v`).

## Local Run

From `fullstack/`:

```bash
bash API_tests/run_api_tests.sh
```

## Output

- Maven console log (stdout)
- XML reports: `fullstack/backend/target/failsafe-reports/`
- Summary file: `fullstack/API_tests/.summary`
