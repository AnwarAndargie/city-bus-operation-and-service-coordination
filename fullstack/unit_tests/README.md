# Unit Tests

This directory contains the Dockerized backend unit test runner for BusNexus.

## Script

- `run_unit_tests.sh`: runs `./mvnw test` in a Maven container against `fullstack/backend`.

## How It Works

1. Clears previous Maven `target/` artifacts inside the backend workspace.
2. Executes backend unit tests with cached local Maven dependencies (`$HOME/.m2`).
3. Reads Surefire XML reports from `backend/target/surefire-reports/`.
4. Writes case counts to `unit_tests/.summary` for aggregation by `fullstack/run_tests.sh`.

## Local Run

From `fullstack/`:

```bash
bash unit_tests/run_unit_tests.sh
```

## Output

- Maven console log (stdout)
- XML reports: `fullstack/backend/target/surefire-reports/`
- Summary file: `fullstack/unit_tests/.summary`
