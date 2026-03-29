# BusNexus - City Bus Operation and Service Coordination Platform

## Quick Start (Docker only)

From the `fullstack/` directory:

```bash
cp .env.example .env
docker compose up -d --build
```

## Optional Local Backend Run (non-Docker)

If Docker is unavailable, you can run backend directly with Java 21:

```bash
java -version
```

Expected major version: `21`.

```bash
cd backend
./mvnw spring-boot:run
```

Requirements:

- JDK 21 installed on host
- PostgreSQL and RabbitMQ reachable with env values from `.env`

## Service Endpoints

| Service | Address | Notes |
|---|---|---|
| Frontend | http://localhost:4200 | Angular SPA |
| Backend API | http://localhost:8080 | Spring Boot REST API |
| Backend Health | http://localhost:8080/actuator/health | Liveness/readiness check |
| PostgreSQL | localhost:55432 | Database `busnexus` |
| RabbitMQ AMQP | amqp://localhost:5672 | Internal queue transport |
| RabbitMQ Management | http://localhost:15672 | Default user from `.env` |

Operational note:

- Actuator exposes only `/actuator/health` and `/actuator/info`.
- Keep backend bound to trusted LAN/host interfaces when running outside local development.

## Seed Accounts

The bootstrap dataset creates local test users:

- `passenger01` / `password`
- `dispatcher01` / `password`
- `dispatcher02` / `password`
- `admin01` / `password`

## Verification Flow

```bash
docker compose ps
curl http://localhost:8080/actuator/health
curl http://localhost:8080/api/v1/system/status
```

Then open `http://localhost:4200` and sign in with one of the seed accounts.

## Test Execution

Run the one-click test orchestrator:

```bash
./run_tests.sh
```

This executes:

- backend unit tests in Docker (`fullstack/unit_tests/run_unit_tests.sh`)
- backend API integration tests in Docker (`fullstack/API_tests/run_api_tests.sh`)
- frontend production build + utility/unit tests in Docker (`npm run build && npm test` under `fullstack/frontend`)

You can also run test groups directly:

```bash
bash unit_tests/run_unit_tests.sh
bash API_tests/run_api_tests.sh
```

## Shutdown and Cleanup

```bash
docker compose down -v
```
